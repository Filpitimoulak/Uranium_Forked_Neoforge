package dev.uranium.client.distant;

import dev.uranium.Uranium;
import dev.uranium.distant.CalmColors;
import dev.uranium.mixin.UraniumMixinPlugin;
import java.io.IOException;

/** The menu's switch for Calm Colors. */
public final class CalmLand {
   private CalmLand() {
   }

   public static void turn(boolean on) {
      if (on != CalmColors.isOn()) {
         CalmColors.use(on);
         DistantLand.colorsChanged();

         try {
            UraniumMixinPlugin.states().choices().set(CalmColors.NAME, on, CalmColors.USUALLY_ON);
         } catch (IOException e) {
            Uranium.LOGGER.error("Could not save the choice for the colors of distant land", e);
         }
      }
   }
}
