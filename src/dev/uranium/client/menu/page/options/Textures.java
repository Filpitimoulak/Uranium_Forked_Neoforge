package dev.uranium.client.menu.page.options;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.TextureFilteringMethod;

/** The options that all textures have to be made again for. That happens once when the player leaves the page, not at every step. */
record Textures(int mipmaps, int anisotropy, TextureFilteringMethod filtering) {
	static Textures now() {
		Options options = Minecraft.getInstance().options;
		return new Textures(options.mipmapLevels().get(), options.maxAnisotropyBit().get(), options.textureFiltering().get());
	}

	/** @param before how they were when the page came up */
	static void applyChanges(Textures before) {
		Textures now = now();
		if (!now.equals(before)) {
			Minecraft game = Minecraft.getInstance();
			game.updateMaxMipLevel(now.mipmaps);
			game.delayTextureReload();
		}
	}
}
