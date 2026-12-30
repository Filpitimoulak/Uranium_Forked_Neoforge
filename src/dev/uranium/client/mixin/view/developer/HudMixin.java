package dev.uranium.client.mixin.view.developer;

import dev.uranium.client.developer.Overlay;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class HudMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void uranium$drawNumbers(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		Overlay.draw(graphics);
	}
}
