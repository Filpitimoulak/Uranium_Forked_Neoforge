package dev.uranium.client.mixin.view.window;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import dev.uranium.client.window.Handover;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkSemaphoreWaitInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VulkanCommandEncoder.class)
abstract class VulkanCommandEncoderMixin {
	/**
	 * Asks whether the graphics card is done with an old frame. Even without any patience the driver only answers once the window has its
	 * picture, so the answer is "not yet" until then. Every frame waits for the one before the last, so nobody hears that for long.
	 */
	@WrapOperation(method = "awaitSubmitCompletion", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkWaitSemaphores(Lorg/lwjgl/vulkan/VkDevice;Lorg/lwjgl/vulkan/VkSemaphoreWaitInfo;J)I"))
	private int uranium$dontAskNow(VkDevice device, VkSemaphoreWaitInfo info, long patience, Operation<Integer> original) {
		return patience == 0 && Handover.WINDOW.isBusy() ? VK12.VK_TIMEOUT : original.call(device, info, patience);
	}
}
