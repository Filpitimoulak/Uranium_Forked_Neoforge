package dev.uranium.client.loader;

import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import org.joml.Vector3fc;

/** What dev.uranium.loader.NeoforgeSpecific is for both sides, for what only the client has. A dedicated server must never come across this class. */
public final class ClientNeoforgeSpecific {
   private ClientNeoforgeSpecific() {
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
