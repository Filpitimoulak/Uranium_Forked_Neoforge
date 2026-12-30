package dev.uranium.client.mixin.view.water_mask;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.RenderTargetDescriptor;
import dev.uranium.client.vulkan.UnreadMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderTargetDescriptor.class)
abstract class RenderTargetDescriptorMixin {
   @Inject(method = "prepare(Lcom/mojang/blaze3d/pipeline/RenderTarget;)V", at = @At("HEAD"), cancellable = true)
   private void uranium$leaveUnread(RenderTarget target, CallbackInfo ci) {
      if (UnreadMask.isUnread(this)) {
         ci.cancel();
      }
   }
}
