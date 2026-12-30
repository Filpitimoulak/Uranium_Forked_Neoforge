package dev.uranium.client.sky;

import dev.uranium.Uranium;
import dev.uranium.client.distant.DistantLand;
import dev.uranium.client.distant.Range;
import dev.uranium.mixin.UraniumMixinPlugin;
import dev.uranium.module.Choices;
import java.io.IOException;

/** How far the clouds go where distant land is shown: as Minecraft says, as far as the land, or further. */
public final class CloudRange {
   private static final String NAME = "clouds.range";
   private static final int STEPS = 3;
   /** Further away the layer is thinner than a pixel. */
   private static final int MOST = 65536;
   private static final Choices CHOICES = UraniumMixinPlugin.states().choices();
   private static int step = "false".equals(System.getProperty("uranium.enabled")) ? 0 : Math.clamp(CHOICES.number(NAME, 0), 0, STEPS - 1);

   private CloudRange() {
   }

   /** In blocks, 0 if Minecraft decides. */
   public static int blocks() {
      if (step == 0 || !DistantLand.isShown()) {
         return 0;
      }

      return (int)Math.min(step == 1 ? Range.blocks() : 4L * Range.blocks(), MOST);
   }

   /** Never less than what Minecraft's own setting gives. */
   public static float of(float usual) {
      return Math.max(usual, blocks());
   }

   public static int steps() {
      return STEPS;
   }

   public static int step() {
      return step;
   }

   public static void choose(int step) {
      if (CloudRange.step != step) {
         CloudRange.step = step;

         try {
            CHOICES.setNumber(NAME, step);
         } catch (IOException e) {
            Uranium.LOGGER.error("Could not save the range of the clouds", e);
         }
      }
   }
}
