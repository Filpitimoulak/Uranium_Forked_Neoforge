package dev.uranium.client.distant;

import dev.uranium.Uranium;
import dev.uranium.mixin.UraniumMixinPlugin;
import dev.uranium.module.Choices;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * Air between the player and far hills. The game's fog only gets thicker toward the end of the land, so with a long range the first hills and the last ones look
 * equally clear. This depends on the distance in blocks, starts with nothing at the last real chunk and never hides anything completely.
 */
public final class Haze {
   private static final String NAME = "distant.haze";
   /** What players get who never chose. */
   public static final int USUAL = 1;
   /** Off, light, strong: how much of a hill it can hide at most, in thousandths, and after how many blocks it is 63 % of that. */
   private static final int[] MOST = new int[]{0, 600, 800};
   private static final int[] LENGTH = new int[]{1, 14000, 6000};
   private static final Choices CHOICES = UraniumMixinPlugin.states().choices();
   private static int step = Math.clamp(CHOICES.number(NAME, USUAL), 0, 2);

   private Haze() {
   }

   /** So many blocks above the sea 37 % of the haze is left. */
   public static final float HEIGHT = 600.0F;

   /** Where the haze lies. */
   public static float sea() {
      ClientLevel level = Minecraft.getInstance().level;
      return level == null ? 63.0F : level.getSeaLevel();
   }

   public static int most() {
      return MOST[step];
   }

   public static int length() {
      return LENGTH[step];
   }

   public static int steps() {
      return MOST.length;
   }

   public static int step() {
      return step;
   }

   public static void choose(int step) {
      if (Haze.step != step) {
         Haze.step = step;

         try {
            CHOICES.setNumber(NAME, step);
         } catch (IOException e) {
            Uranium.LOGGER.error("Could not save the choice for the haze of distant land", e);
         }
      }
   }
}
