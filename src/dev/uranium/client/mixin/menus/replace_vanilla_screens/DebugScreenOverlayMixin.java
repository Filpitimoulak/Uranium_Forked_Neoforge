package dev.uranium.client.mixin.menus.replace_vanilla_screens;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.uranium.client.menu.page.Page;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** The debug screen stays away for as long as one of our pages is open. The game would draw it on top of them. */
@Mixin(DebugScreenOverlay.class)
abstract class DebugScreenOverlayMixin {
	@ModifyReturnValue(method = "showDebugScreen", at = @At("RETURN"))
	private boolean uranium$notBehindMenus(boolean shown) {
		return shown && !uranium$isCovered();
	}

	/** The game draws it without asking {@code showDebugScreen}. */
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void uranium$notOnTopOfMenus(CallbackInfo info) {
		if (uranium$isCovered()) {
			info.cancel();
		}
	}

	@Unique
	private static boolean uranium$isCovered() {
		return Page.in(Minecraft.getInstance().gui.screen()) != null;
	}
}
