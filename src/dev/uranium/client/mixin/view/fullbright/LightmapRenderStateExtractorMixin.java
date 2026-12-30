package dev.uranium.client.mixin.view.fullbright;

import dev.uranium.client.view.Fullbright;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapRenderStateExtractorMixin {
	/** The light that is everywhere, even without lamps and sky, becomes as bright as it gets. The Darkness effect still takes its part away. */
	@Inject(method = "extract", at = @At("TAIL"))
	private void uranium$lightEverything(LightmapRenderState state, float partialTicks, CallbackInfo info) {
		if (state.needsUpdate && Fullbright.isOn()) {
			state.ambientColor = LightmapRenderStateExtractor.WHITE;
		}
	}
}
