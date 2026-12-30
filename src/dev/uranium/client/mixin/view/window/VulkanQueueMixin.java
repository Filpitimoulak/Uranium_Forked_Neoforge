package dev.uranium.client.mixin.view.window;

import com.mojang.renderpearl.backend.vulkan.VulkanQueue;
import dev.uranium.client.window.Handover;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pictures for the window go through the same queue as all other work, and only one thread may use it at a time. */
@Mixin(VulkanQueue.class)
abstract class VulkanQueueMixin {
	@Inject(method = "waitIdle", at = @At("HEAD"))
	private void uranium$waitForLastPicture(CallbackInfo ci) {
		Handover.WINDOW.finish();
	}
}
