package net.fabricmc.fabric.api.client.renderer.v1.sprite;

import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadView;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Only for compiling, never in the jar: the part of Fabric API (Apache-2.0) that Uranium asks, with the names it has there. */
public interface SpriteFinder {
   TextureAtlasSprite find(QuadView quad);
}
