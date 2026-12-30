package dev.uranium.client.mixin.view.developer;

import com.mojang.renderpearl.backend.vulkan.VulkanGpuSurface;
import dev.uranium.client.timer.FrameTimes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Waiting for the window is no work of the card. */
@Mixin(VulkanGpuSurface.class)
abstract class VulkanGpuSurfaceMixin {
   private static final String WAIT = "Lcom/mojang/renderpearl/backend/vulkan/VulkanCommandEncoder;waitSemaphore(JJJ)V";

   @Inject(method = "blitFromTexture", at = @At(value = "INVOKE", target = WAIT))
   private void uranium$startWaiting(CallbackInfo ci) {
      FrameTimes.beforeWindow();
   }

   @Inject(method = "blitFromTexture", at = @At(value = "INVOKE", target = WAIT, shift = Shift.AFTER))
   private void uranium$endWaiting(CallbackInfo ci) {
      FrameTimes.afterWindow();
   }
}
