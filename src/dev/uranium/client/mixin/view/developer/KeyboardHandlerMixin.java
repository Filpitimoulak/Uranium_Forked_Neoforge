package dev.uranium.client.mixin.view.developer;

import com.mojang.blaze3d.platform.InputConstants;
import dev.uranium.client.developer.DeveloperKeys;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	/** Before the game, so that it works in every menu. The game may use the key, too: with Ctrl and Alt it means nothing there. */
	@Inject(method = "keyPress", at = @At("HEAD"))
	private void uranium$openDeveloperMenu(long handle, int action, KeyEvent event, CallbackInfo ci) {
		if (action == InputConstants.PRESS && handle == this.minecraft.getWindow().handle()) {
			DeveloperKeys.press(event);
		}
	}
}
