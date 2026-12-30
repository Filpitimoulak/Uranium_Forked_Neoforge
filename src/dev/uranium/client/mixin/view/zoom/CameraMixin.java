package dev.uranium.client.mixin.view.zoom;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.view.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Camera.class)
abstract class CameraMixin {
	@WrapOperation(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;calculateFov(F)F"))
	private float uranium$lookCloser(Camera camera, float partialTicks, Operation<Float> original) {
		return Zoom.angle(original.call(camera, partialTicks));
	}

	/** Zoom the hand's perspective in lockstep so it smoothly slides out of and back into frame. */
	@WrapOperation(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;calculateHudFov(F)F"))
	private float uranium$zoomHand(Camera camera, float partialTicks, Operation<Float> original) {
		return Zoom.handAngle(original.call(camera, partialTicks));
	}
}
