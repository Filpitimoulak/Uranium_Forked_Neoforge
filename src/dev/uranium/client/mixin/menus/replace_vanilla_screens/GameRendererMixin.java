package dev.uranium.client.mixin.menus.replace_vanilla_screens;

import dev.uranium.client.menu.data.LastFrame;
import dev.uranium.client.menu.page.Backdrop;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

/** The moment when the world is drawn, but the hand is not yet. */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"), require = 0)
	private void uranium$worldIsDrawn(CallbackInfo info) {
		LastFrame.worldIsDrawn();
		Backdrop.worldIsDrawn(); // Second, because it may draw over the world.
	}
}
