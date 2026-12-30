package dev.uranium.client.mixin.core;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import dev.uranium.client.vulkan.VulkanAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanDevice.class)
abstract class VulkanDeviceMixin {
   @Inject(method = "close", at = @At("HEAD"))
   private void uranium$leaveNothingBehind(CallbackInfo ci) {
      VulkanAccess.closing((VulkanDevice)(Object)this);
   }
}
