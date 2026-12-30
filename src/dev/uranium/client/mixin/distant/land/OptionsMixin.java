package dev.uranium.client.mixin.distant.land;

import dev.uranium.client.distant.DistantLand;
import net.minecraft.client.Options;
import net.minecraft.client.renderer.state.OptionsRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Options.class)
abstract class OptionsMixin {
	/** New chunks fade in from the color of the sky. With land behind them that would look like holes. The option itself stays as it is. */
	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void uranium$dontFade(OptionsRenderState state, CallbackInfo ci) {
		if (DistantLand.isShown()) {
			state.chunkSectionFadeInTime = 0;
		}
	}
}
