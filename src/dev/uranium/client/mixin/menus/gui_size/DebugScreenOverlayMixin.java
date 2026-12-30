package dev.uranium.client.mixin.menus.gui_size;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.view.GuiSize;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.Minecraft;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** The debug screen has a size of its own, which is always a whole one. */
@Mixin(DebugScreenOverlay.class)
abstract class DebugScreenOverlayMixin {
	@WrapOperation(method = "*", at = @At(value = "INVOKE", target = "Lorg/joml/Matrix3x2fStack;scale(FF)Lorg/joml/Matrix3x2f;"))
	private Matrix3x2f uranium$keepWhole(Matrix3x2fStack pose, float x, float y, Operation<Matrix3x2f> original) {
		float rest = (float) (Minecraft.getInstance().getWindow().getGuiScale() / GuiSize.now());
		return original.call(pose, x * rest, y * rest);
	}
}
