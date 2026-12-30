package dev.uranium.client.mixin.view.joined_passes;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.backend.vulkan.checkpoints.CheckpointExtension;
import dev.uranium.client.vulkan.OpenPass;
import dev.uranium.client.vulkan.PassJoint;
import org.jspecify.annotations.Nullable;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A finished pass stays open until any other command asks where to go. If a pass with the same pictures comes first, it simply goes on in the open one. */
@Mixin(VulkanCommandEncoder.class)
abstract class VulkanCommandEncoderMixin implements OpenPass {
   @Shadow
   @Final
   private VulkanDevice device;
   @Shadow
   @Final
   private CheckpointExtension.CheckpointStorage checkpointStorage;
   @Shadow
   private @Nullable VulkanRenderPass currentRenderPass;
   @Shadow
   private @Nullable VkCommandBuffer currentCommandBuffer;
   /** How the pass began that is drawn now or still open. */
   @Unique
   private @Nullable RenderPassDescriptor uranium$began;
   /** Finished for the game, not yet for the card. */
   @Unique
   private @Nullable VulkanRenderPass uranium$open;
   @Unique
   private boolean uranium$ending;

   @Shadow
   public abstract void submitRenderPass();

   @Override
   public @Nullable RenderPassDescriptor uranium$openPass() {
      return this.uranium$open == null ? null : this.uranium$began;
   }

   /** Behind the head of the method: there the clear of terrain.depth_clears has already become a part of the pass. */
   @Inject(
      method = "createRenderPass",
      at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanDevice;instance()Lcom/mojang/renderpearl/backend/vulkan/VulkanInstance;", ordinal = 0),
      cancellable = true
   )
   private void uranium$goOn(CallbackInfoReturnable<RenderPassBackend> cir, @Local(argsOnly = true) RenderPassDescriptor pass) {
      if (this.uranium$open != null && PassJoint.fits(this.uranium$began, pass)) {
         VkCommandBuffer commands = this.currentCommandBuffer;
         this.uranium$open = null;
         this.device.instance().debug().endDebugGroup(commands);
         this.device.instance().debug().beginDebugGroup(commands, pass.label());
         PassJoint.clearDepth(commands, pass);
         var view = pass.attachments().getFirst().textureView();
         this.currentRenderPass = new VulkanRenderPass(
            this.device, (VulkanCommandEncoder)(Object)this, commands, this.checkpointStorage, pass.renderArea(), view.getWidth(0), view.getHeight(0), pass.label()
         );
         cir.setReturnValue(this.currentRenderPass);
      } else {
         this.uranium$end();
         this.uranium$began = pass;
      }
   }

   @WrapMethod(method = "submitRenderPass")
   private void uranium$keepOpen(Operation<Void> original) {
      if (this.uranium$ending || this.currentRenderPass == null || !PassJoint.canStayOpen(this.uranium$began)) {
         original.call();
      } else {
         this.uranium$open = this.currentRenderPass;
         this.currentRenderPass = null;
      }
   }

   @Inject(method = "commandBuffer", at = @At("HEAD"))
   private void uranium$endBeforeOthers(CallbackInfoReturnable<VkCommandBuffer> cir) {
      this.uranium$end();
   }

   @Inject(method = "endCommandBuffer", at = @At("HEAD"))
   private void uranium$endBeforeHandingIn(CallbackInfo ci) {
      this.uranium$end();
   }

   @Unique
   private void uranium$end() {
      if (this.uranium$open != null) {
         this.currentRenderPass = this.uranium$open;
         this.uranium$open = null;
         this.uranium$ending = true;

         try {
            this.submitRenderPass();
         } finally {
            this.uranium$ending = false;
         }
      }
   }
}
