package dev.uranium.client.mixin.terrain.gathered_uploads;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import dev.uranium.client.vulkan.GatheredUploads;
import java.nio.ByteBuffer;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every command asks commandBuffer() where to go, so the wait that is owed goes in there, in front of the first command that is no upload. */
@Mixin(VulkanCommandEncoder.class)
abstract class VulkanCommandEncoderMixin {
   @Shadow
   private @Nullable VkCommandBuffer currentCommandBuffer;
   @Unique
   private final GatheredUploads uranium$uploads = new GatheredUploads();
   @Unique
   private boolean uranium$uploading;

   @Shadow
   public static void memoryBarrier(VkCommandBuffer commandBuffer, MemoryStack stack) {
   }

   @WrapMethod(method = "writeToBuffer")
   private void uranium$gatherWrite(GpuBufferSlice destination, ByteBuffer data, Operation<Void> original) {
      // What it copies from is fresh memory of this frame that no other upload touches.
      long buffer = ((VulkanGpuBuffer)destination.buffer()).vkBuffer();
      if (!this.uranium$uploads.isFree(buffer, destination.offset(), data.remaining(), true)) {
         this.uranium$waitNow();
      }

      int length = data.remaining();
      this.uranium$upload(() -> original.call(destination, data));
      this.uranium$uploads.add(buffer, destination.offset(), length, true);
   }

   @WrapMethod(method = "copyToBuffer")
   private void uranium$gatherCopy(GpuBufferSlice source, GpuBufferSlice target, Operation<Void> original) {
      long from = ((VulkanGpuBuffer)source.buffer()).vkBuffer();
      long to = ((VulkanGpuBuffer)target.buffer()).vkBuffer();
      if (!this.uranium$uploads.isFree(from, source.offset(), source.length(), false)
         || !this.uranium$uploads.isFree(to, target.offset(), source.length(), true)) {
         this.uranium$waitNow();
      }

      this.uranium$upload(() -> original.call(source, target));
      this.uranium$uploads.add(from, source.offset(), source.length(), false);
      this.uranium$uploads.add(to, target.offset(), source.length(), true);
   }

   @Unique
   private void uranium$upload(Runnable copy) {
      this.uranium$uploading = true;

      try {
         copy.run();
      } finally {
         this.uranium$uploading = false;
      }
   }

   @WrapOperation(
      method = {"writeToBuffer", "copyToBuffer"},
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanCommandEncoder;memoryBarrier(Lorg/lwjgl/system/MemoryStack;)V"
      )
   )
   private void uranium$waitLater(VulkanCommandEncoder self, MemoryStack stack, Operation<Void> original) {
   }

   @Inject(method = "commandBuffer", at = @At("HEAD"))
   private void uranium$waitBeforeCommand(CallbackInfoReturnable<VkCommandBuffer> cir) {
      if (!this.uranium$uploading) {
         this.uranium$waitNow();
      }
   }

   /** Not kept back during an upload: getting its memory can hand in another command buffer. */
   @Inject(method = "endCommandBuffer", at = @At("HEAD"))
   private void uranium$waitBeforeEnd(CallbackInfo ci) {
      this.uranium$waitNow();
   }

   @Unique
   private void uranium$waitNow() {
      if (this.uranium$uploads.isWaiting()) {
         this.uranium$uploads.clear();
         if (this.currentCommandBuffer != null) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
               memoryBarrier(this.currentCommandBuffer, stack);
            }
         }
      }
   }
}
