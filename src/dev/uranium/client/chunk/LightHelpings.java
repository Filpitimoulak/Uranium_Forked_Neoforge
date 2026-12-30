package dev.uranium.client.chunk;

import dev.uranium.mixin.UraniumMixinPlugin;

public final class LightHelpings {
   /** Without this part the game copies the list of all light for every helping, so there small ones would cost more than they bring. */
   private static final int FEWEST = UraniumMixinPlugin.states().isOn("world.light_copies") ? 1 : 10;

   private LightHelpings() {
   }

   /** Never more than the game takes itself. */
   public static int count(Helpings helpings, int waiting, int game) {
      return Math.min(game, Math.max(FEWEST, helpings.share(waiting)));
   }
}
