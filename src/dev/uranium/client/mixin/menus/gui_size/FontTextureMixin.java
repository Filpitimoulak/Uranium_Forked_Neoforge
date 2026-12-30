package dev.uranium.client.mixin.menus.gui_size;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.SamplerCache;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import java.nio.ByteBuffer;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.renderer.texture.TextureResources;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps font atlas gutters transparent and edge-clamped so fractional GUI-size subpixel sampling never pulls
 * uninitialized VRAM or wrapped atlas edges into glyph borders.
 */
@Mixin(FontTexture.class)
abstract class FontTextureMixin {
	@Unique
	private static final int URANIUM$ATLAS_SIZE = 256;
	@Unique
	private static final ByteBuffer URANIUM$ZERO_PIXELS = ByteBuffer.allocateDirect(URANIUM$ATLAS_SIZE * URANIUM$ATLAS_SIZE * 4);

	@Shadow
	@Final
	private TextureResources texture;

	@WrapOperation(
			method = "<init>",
			at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/SamplerCache;getRepeat(Lcom/mojang/renderpearl/api/textures/FilterMode;)Lcom/mojang/renderpearl/api/textures/GpuSampler;")
	)
	private GpuSampler uranium$clampFontAtlas(SamplerCache cache, FilterMode filter, Operation<GpuSampler> original) {
		return cache.getClampToEdge(filter);
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void uranium$clearFontAtlas(CallbackInfo info) {
		GpuTexture gpuTexture = this.texture.texture();
		int width = gpuTexture.getWidth(0);
		int height = gpuTexture.getHeight(0);
		int bytes = width * height * gpuTexture.getFormat().blockSize();
		ByteBuffer zeros = bytes <= URANIUM$ZERO_PIXELS.capacity()
				? URANIUM$ZERO_PIXELS.slice(0, bytes)
				: ByteBuffer.allocateDirect(bytes);
		RenderSystem.getDevice().createCommandEncoder().writeToTexture(gpuTexture, zeros, 0, 0, 0, 0, width, height);
	}
}
