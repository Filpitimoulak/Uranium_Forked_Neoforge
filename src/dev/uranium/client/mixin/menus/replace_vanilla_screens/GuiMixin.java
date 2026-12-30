package dev.uranium.client.mixin.menus.replace_vanilla_screens;

import dev.uranium.client.menu.page.Swap;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The one place where every screen is opened. */
@Mixin(Gui.class)
abstract class GuiMixin {
	@Shadow
	private boolean clientLevelTeardownInProgress;

	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private @Nullable Screen uranium$openOurPage(@Nullable Screen screen) {
		// While a world is being closed there is nothing to go back to, and the game wants to notice that itself.
		return screen == null && this.clientLevelTeardownInProgress ? null : Swap.instead(screen);
	}
}
