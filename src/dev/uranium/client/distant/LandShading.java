package dev.uranium.client.distant;

import dev.uranium.Uranium;
import dev.uranium.distant.Shading;
import dev.uranium.mixin.UraniumMixinPlugin;
import java.io.IOException;
import net.minecraft.client.Minecraft;

/** The menu's switch for Distant Shading, and what the shader has to know about it. */
public final class LandShading {
   private LandShading() {
   }

   public static void turn(boolean on) {
      if (on != Shading.isOn()) {
         Shading.use(on);
         DistantLand.shadingChanged();

         try {
            UraniumMixinPlugin.states().choices().set(Shading.NAME, on, Shading.USUALLY_ON);
         } catch (IOException e) {
            Uranium.LOGGER.error("Could not save the choice for the shading of distant land", e);
         }
      }
   }

   /** All 0 is the picture without it. */
   static float strength() {
      return Shading.isOn() ? 1.0F : 0.0F;
   }

   /** Without Minecraft's smooth lighting real blocks have no dark corners, so distant ones get none either. */
   static float withoutCorners() {
      return Shading.isOn() && !Minecraft.getInstance().options.ambientOcclusion().get() ? 1.0F : 0.0F;
   }
}
