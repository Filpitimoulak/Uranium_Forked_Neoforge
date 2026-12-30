package dev.uranium.client.sky;

import dev.uranium.Uranium;
import dev.uranium.mixin.UraniumMixinPlugin;
import dev.uranium.module.Choices;
import java.io.IOException;

/** Where the player wants to see the clouds. Only the picture: rain, happy ghasts and the server keep the world's own height. */
public final class CloudHeight {
   private static final String NAME = "clouds.height";
   /** 0: as the dimension or a pack says. */
   private static final int[] STEPS = new int[]{0, 128, 192, 256, 320, 384, 512, 640, 768, 1024, 1280, 1536, 2048};
   private static final Choices CHOICES = UraniumMixinPlugin.states().choices();
   private static int blocks = "false".equals(System.getProperty("uranium.enabled")) ? 0 : Math.clamp(CHOICES.number(NAME, 0), 0, 4096);

   private CloudHeight() {
   }

   /** 0 if the world decides. */
   public static int blocks() {
      return blocks;
   }

   public static float of(float world) {
      return blocks == 0 ? world : blocks;
   }

   public static int steps() {
      return STEPS.length;
   }

   public static int step() {
      if (blocks == 0) {
         return 0;
      }

      int best = 1;

      for (int i = 2; i < STEPS.length; i++) {
         if (Math.abs(STEPS[i] - blocks) < Math.abs(STEPS[best] - blocks)) {
            best = i;
         }
      }

      return best;
   }

   public static void choose(int step) {
      if (blocks != STEPS[step]) {
         blocks = STEPS[step];

         try {
            CHOICES.setNumber(NAME, blocks);
         } catch (IOException e) {
            Uranium.LOGGER.error("Could not save the height of the clouds", e);
         }
      }
   }
}
