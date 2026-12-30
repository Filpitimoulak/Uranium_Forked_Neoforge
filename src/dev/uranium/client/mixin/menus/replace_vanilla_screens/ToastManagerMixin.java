package dev.uranium.client.mixin.menus.replace_vanilla_screens;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.menu.page.pause.PausePage;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** The pause menu shows the song by itself, so the game leaves it out there. Without this it would be there twice. */
@Mixin(ToastManager.class)
abstract class ToastManagerMixin {
	@WrapOperation(method = "extractRenderState", at = @At(value = "CONSTANT", args = "classValue=net/minecraft/client/gui/screens/PauseScreen"), require = 0)
	private boolean uranium$isPauseMenu(Object screen, Operation<Boolean> original) {
		return original.call(screen) || screen instanceof PausePage;
	}
}
