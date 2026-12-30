package dev.uranium.client.mixin.menus.gui_size;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.SamplerCache;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import dev.uranium.client.view.GuiSize;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** Players, books and signs in menus are drawn at the next larger whole size first. Made smaller, their pixels have to be blended. */
@Mixin(PictureInPictureRenderer.class)
abstract class PictureInPictureRendererMixin {
	@WrapOperation(method = "blitTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/SamplerCache;getRepeat(Lcom/mojang/renderpearl/api/textures/FilterMode;)Lcom/mojang/renderpearl/api/textures/GpuSampler;"))
	private GpuSampler uranium$blendPixels(SamplerCache samplers, FilterMode filter, Operation<GpuSampler> original) {
		return GuiSize.isBetween() ? samplers.getClampToEdge(FilterMode.LINEAR) : original.call(samplers, filter);
	}
}
