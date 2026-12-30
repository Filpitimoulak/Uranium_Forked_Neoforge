package dev.uranium.client.mixin.menus.gui_size;

import dev.uranium.client.view.GuiSize;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	/** Here the game notes its whole size for the coming frame, too. */
	@Inject(method = "extractWindow", at = @At("TAIL"))
	private void uranium$rememberSize(CallbackInfo info) {
		GuiSize.startFrame();
	}
}
