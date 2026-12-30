package net.fabricmc.fabric.api.client.renderer.v1.mesh;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

/** Only for compiling, never in the jar: the part of Fabric API (Apache-2.0) that Uranium asks, with the names it has there. */
public interface QuadView {
   int color(int vertex);

   Direction lightFace();

   @Nullable Direction cullFace();

   default BakedQuad toBakedQuad(TextureAtlasSprite sprite) {
      throw new UnsupportedOperationException();
   }
}
