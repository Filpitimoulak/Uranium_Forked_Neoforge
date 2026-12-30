package net.fabricmc.fabric.api.client.renderer.v1.sprite;

/** Only for compiling, never in the jar: the part of Fabric API (Apache-2.0) that Uranium asks, with the names it has there. */
public interface FabricTextureAtlas {
   default SpriteFinder spriteFinder() {
      throw new UnsupportedOperationException();
   }
}
