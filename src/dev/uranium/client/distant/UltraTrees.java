package dev.uranium.client.distant;

import dev.uranium.Uranium;
import dev.uranium.client.menu.page.Words;
import dev.uranium.distant.LandPlants;
import dev.uranium.distant.LandView;
import dev.uranium.generation.trees.FixedTrees;
import dev.uranium.mixin.UraniumMixinPlugin;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.io.IOException;
import net.minecraft.client.Minecraft;

/**
 * Ultra Trees: close by, distant land never shows a guessed tree. It stands there without any until the trees of the real chunks are worked out, and those come before land that is further away.
 * Only in a world made with Fixed Trees, nowhere else can anybody know where its trees will stand. Everywhere else, and switched off, nothing is different.
 */
public final class UltraTrees {
   public static final String NAME = "distant.ultra_trees";
   public static final boolean USUALLY_ON = false;
   /** So many blocks around the player no tree is guessed. */
   public static final int DISTANCE = 1024;
   private static volatile boolean on = UraniumMixinPlugin.states().choices().get(NAME, USUALLY_ON);

   /** A piece without trees stays so for that many blocks more, or it would change to and fro at the border. */
   static final int AHEAD = 256;

   private UltraTrees() {
   }

   /** What the player has chosen, also in a world where it does nothing. */
   public static boolean isOn() {
      return on;
   }

   /** Works at once. */
   public static void turn(boolean on) {
      if (on != UltraTrees.on) {
         UltraTrees.on = on;

         try {
            UraniumMixinPlugin.states().choices().set(NAME, on, USUALLY_ON);
         } catch (IOException e) {
            Uranium.LOGGER.error("Could not save the choice for the trees of distant land", e);
         }

         DistantLand.treesChanged();
      }
   }

   /** Whether it changes anything in the world that is open. */
   public static boolean works() {
      return on && FixedTrees.isActive();
   }

   /** Why it does nothing in the world that is open, whether it is on or not. Empty if it does something there, or if no world is open. */
   public static String whyNothing() {
      return Minecraft.getInstance().level == null || FixedTrees.isActive() ? "" : Words.ours("uranium.quality.ultra_trees.nothing");
   }

   /** Where it works just now. coarse: wide pieces close by that only stand there until finer land comes. wide: other wide pieces close by, those may have guessed trees. guessed: pieces that came close with guessed trees. Those stay until the real ones are there, or they would vanish and come back. real: missing pieces in whose place a wider one shows real trees. It stays until they have theirs, so they wait. Nobody changes it afterwards. */
   record Near(double x, double z, LandView view, LongOpenHashSet coarse, LongOpenHashSet wide, LongOpenHashSet guessed, LongOpenHashSet real) {
      /** Blocks from the player to the closest place of this tile. */
      double away(long key) {
         double size = 32 << LandView.level(key);
         double fromX = LandView.tileX(key) * size;
         double fromZ = LandView.tileZ(key) * size;
         return Math.hypot(Math.max(0.0, Math.max(fromX - this.x, this.x - fromX - size)), Math.max(0.0, Math.max(fromZ - this.z, this.z - fromZ - size)));
      }

      /** Whether this wide piece shows no trees, as finer land comes in its place. */
      boolean isCoarse(long key) {
         return this.coarse.contains(key) || !LandPlants.hasExact(LandView.level(key)) && this.away(key) < DISTANCE && !this.wide.contains(key) && this.view.mayGetParts(key);
      }

      /** Whether this piece shows real trees or none. Wider ones never have the real ones. */
      boolean isNear(long key) {
         return LandPlants.hasExact(LandView.level(key)) && this.away(key) < DISTANCE;
      }
   }
}
