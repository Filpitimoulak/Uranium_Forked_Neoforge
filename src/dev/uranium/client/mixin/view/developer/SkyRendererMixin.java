package dev.uranium.client.mixin.view.developer;

import dev.uranium.client.developer.Testing;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin {
	/** As in a dimension without a sky. */
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void uranium$noSky(ClientLevel level, float partialTicks, Camera camera, SkyRenderState state, CallbackInfo ci) {
		if (Testing.isSkyLoud()) {
			state.skybox = DimensionType.Skybox.NONE;
		}
	}
}
