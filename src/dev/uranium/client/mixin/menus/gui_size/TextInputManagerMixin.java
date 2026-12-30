package dev.uranium.client.mixin.menus.gui_size;

import com.mojang.blaze3d.platform.TextInputManager;
import com.mojang.blaze3d.platform.Window;
import dev.uranium.client.view.GuiSize;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** The window in which the system offers Chinese or Japanese words opens next to the text field. */
@Mixin(TextInputManager.class)
abstract class TextInputManagerMixin {
	@Shadow
	@Final
	private Window window;

	@ModifyVariable(method = "setTextInputArea", at = @At("STORE"), ordinal = 0)
	private double uranium$exactScale(double scale) {
		return scale * GuiSize.now() / this.window.getGuiScale();
	}
}
