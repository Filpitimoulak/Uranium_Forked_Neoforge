package dev.uranium.client.mixin.view.window;

import com.mojang.renderpearl.backend.vulkan.VulkanQueue;
import dev.uranium.client.window.Handover;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanQueue.Submission.class)
abstract class SubmissionMixin {
	@Inject(method = "close", at = @At("HEAD"))
	private void uranium$waitForLastPicture(CallbackInfo ci) {
		Handover.WINDOW.finish();
	}
}
