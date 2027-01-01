package dev.uranium.client.vertex;

import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import org.joml.Vector3fc;

/** Which faces Uranium may write itself. A face of a model can bring colors and normals of its own, and those are left to the game. */
public final class PlainFaces {
   private PlainFaces() {
   }

   /** Whether VertexConsumer.putBakedQuad draws a face by its direction and its tint alone. Here it can have colors and normals of its own too, and one that lies askew has. */
   public static boolean isPlain(BakedQuad quad) {
      if (quad.bakedColors() != BakedColors.DEFAULT || !(quad.bakedNormals() instanceof BakedNormals.PerQuad(int normal))) {
         return false;
      }

      Vector3fc straight = quad.direction().getUnitVec3f();
      return BakedNormals.isUnspecified(normal) || normal == BakedNormals.pack(straight.x(), straight.y(), straight.z());
   }
}
