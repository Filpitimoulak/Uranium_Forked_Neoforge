package dev.uranium.client.loader;

import net.minecraft.client.resources.model.geometry.BakedQuad;

/** What dev.uranium.loader.GameDifferences is for both sides, for what only the client has. A dedicated server must never come across this class. */
public final class ClientGameDifferences {
   private ClientGameDifferences() {
   }

   /** Whether VertexConsumer.putBakedQuad draws a face by its direction and its tint alone. */
   public static boolean isPlain(BakedQuad quad) {
      return true;
   }
}
