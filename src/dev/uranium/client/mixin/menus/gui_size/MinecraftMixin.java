package dev.uranium.client.mixin.menus.gui_size;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.Window;
import dev.uranium.client.view.GuiSize;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@WrapOperation(method = "resizeGui", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;setGuiScale(I)V"))
	private void uranium$sizeInBetween(Window window, int whole, Operation<Void> original) {
		original.call(window, whole);
		GuiSize.refine(window, whole);
	}
}
