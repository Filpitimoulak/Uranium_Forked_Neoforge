package dev.uranium.client.mixin.view.window;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.api.device.GpuSurface.PresentMode;
import com.mojang.renderpearl.backend.vulkan.D3D12GpuSurface;
import dev.uranium.client.window.Handover;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(D3D12GpuSurface.class)
abstract class D3D12GpuSurfaceMixin {
   @Shadow
   private PresentMode mode;

   @WrapMethod(method = "present")
   private void uranium$presentMeanwhile(Operation<Void> original) {
      if (this.mode == PresentMode.IMMEDIATE) {
         Operation var2 = original;
         Handover.WINDOW.give(() -> var2.call(new Object[0]));
      } else {
         original.call(new Object[0]);
      }
   }

   @Inject(method = {"blitFromTexture", "configure", "close"}, at = @At("HEAD"))
   private void uranium$waitForLastPicture(CallbackInfo ci) {
      Handover.WINDOW.finish();
   }
}
