package dev.uranium.client.mixin.timers;

import com.mojang.renderpearl.backend.vulkan.VulkanGpuSurface;
import dev.uranium.client.timer.PassTimers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanGpuSurface.class)
abstract class VulkanGpuSurfaceMixin {
   private static final String WAIT = "Lcom/mojang/renderpearl/backend/vulkan/VulkanCommandEncoder;waitSemaphore(JJJ)V";

   @Inject(method = "blitFromTexture", at = @At(value = "INVOKE", target = WAIT))
   private void uranium$startWaiting(CallbackInfo ci) {
      PassTimers.waitForWindow();
   }

   @Inject(method = "blitFromTexture", at = @At(value = "INVOKE", target = WAIT, shift = Shift.AFTER))
   private void uranium$startCopying(CallbackInfo ci) {
      PassTimers.lastCopy();
   }
}
