package dev.uranium.client.distant;

import dev.uranium.Uranium;
import dev.uranium.distant.BlendedColors;
import dev.uranium.mixin.UraniumMixinPlugin;
import java.io.IOException;
import net.minecraft.client.Minecraft;

/** The menu's switch for Blended Colors, and the game's Biome Blend that it follows. */
public final class BlendedLand {
   private static int blocks = -1;

   private BlendedLand() {
   }

   public static void turn(boolean on) {
      if (on != BlendedColors.isOn()) {
         BlendedColors.use(on);
         DistantLand.colorsChanged();

         try {
            UraniumMixinPlugin.states().choices().set(BlendedColors.NAME, on, BlendedColors.USUALLY_ON);
         } catch (IOException e) {
            Uranium.LOGGER.error("Could not save the choice for the borders between biomes in distant land", e);
         }
      }
   }

   /** Every frame. Another Biome Blend makes the land anew, as it does with chunks. */
   static void follow() {
      int now = Minecraft.getInstance().options.biomeBlendRadius().get();
      if (now != blocks) {
         blocks = now;
         BlendedColors.setBlocks(now);
         DistantLand.colorsChanged();
      }
   }
}
