package dev.uranium.client.mixin.view.developer;

import dev.uranium.client.developer.Testing;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The picture starts out in the color of the fog. */
@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
	@Inject(method = "setupFog", at = @At("RETURN"))
	private void uranium$loudColor(CallbackInfoReturnable<FogData> cir) {
		if (Testing.isSkyLoud()) {
			cir.getReturnValue().color.set(1, 0, 1, 1);
		}
	}
}
