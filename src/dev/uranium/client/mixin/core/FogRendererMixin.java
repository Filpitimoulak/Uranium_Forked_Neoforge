package dev.uranium.client.mixin.core;

import dev.uranium.client.sky.Fog;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applied late, so that nothing brings the fog back after it has been taken away. */
@Mixin(value = FogRenderer.class, priority = 1500)
abstract class FogRendererMixin {
	@Inject(method = "setupFog", at = @At("RETURN"))
	private void uranium$clearFog(Camera camera, int viewDistance, DeltaTracker deltaTracker, float darkenWorldAmount, ClientLevel level, boolean bossFog,
			CallbackInfoReturnable<FogData> cir) {
		if (!Fog.isShown() && Fog.isOnlyHaze(camera)) {
			Fog.clear(cir.getReturnValue());
		}
	}
}
