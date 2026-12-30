package dev.uranium.client.mixin.terrain.depth_clears;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import dev.uranium.client.vulkan.DepthClears;
import org.joml.Vector4fc;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanCommandEncoder.class)
abstract class VulkanCommandEncoderMixin {
   @Shadow
   public abstract void clearDepthTextureUnsynced(MemoryStack stack, GpuTexture depth, double value);

   @Shadow
   private void memoryBarrier(MemoryStack stack) {
   }

   @WrapMethod(method = "clearDepthTexture")
   private void uranium$clearLater(GpuTexture depth, double value, Operation<Void> original) {
      if (!DepthClears.postpone(depth, value)) {
         original.call(depth, value);
      }
   }

   @ModifyVariable(method = "createRenderPass", at = @At("HEAD"), argsOnly = true)
   private RenderPassDescriptor uranium$clearWithPass(RenderPassDescriptor pass) {
      return DepthClears.join(pass, this::uranium$clearNow);
   }

   @Inject(method = "clearColorAndDepthTextures", at = @At("HEAD"))
   private void uranium$clearedAnyway(GpuTexture color, Vector4fc colorValue, GpuTexture depth, double value, CallbackInfo ci) {
      DepthClears.forget(depth);
   }

   @Unique
   private void uranium$clearNow(GpuTexture depth, double value) {
      try (MemoryStack stack = MemoryStack.stackPush()) {
         this.clearDepthTextureUnsynced(stack, depth, value);
         this.memoryBarrier(stack);
      }
   }

   @Inject(method = {"writeToTexture", "copyBufferToTexture", "copyTextureToBuffer"}, at = @At("HEAD"))
   private void uranium$clearBeforeCopy(CallbackInfo ci, @Local(argsOnly = true) GpuTexture texture) {
      DepthClears.catchUp(texture, this::uranium$clearNow);
   }

   @Inject(method = "copyTextureToTexture", at = @At("HEAD"))
   private void uranium$clearBeforeCopies(
      CallbackInfo ci, @Local(argsOnly = true, ordinal = 0) GpuTexture source, @Local(argsOnly = true, ordinal = 1) GpuTexture destination
   ) {
      DepthClears.catchUp(source, this::uranium$clearNow);
      DepthClears.catchUp(destination, this::uranium$clearNow);
   }
}
