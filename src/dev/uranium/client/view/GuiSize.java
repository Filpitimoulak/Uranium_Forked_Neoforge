package dev.uranium.client.view;

import com.mojang.blaze3d.platform.Window;
import dev.uranium.Uranium;
import dev.uranium.mixin.UraniumMixinPlugin;
import dev.uranium.module.Choices;
import java.io.IOException;
import net.minecraft.client.Minecraft;

public final class GuiSize {
   public static final int PARTS = 20;
   public static final int AUTO = 0;
   private static final String NAME = "gui.size";
   private static final Choices CHOICES = UraniumMixinPlugin.states().choices();
   private static int chosen = CHOICES.number("gui.size", 0);
   private static double now = 1.0;
   private static double drawn = 1.0;

   private GuiSize() {
   }

   public static boolean isAvailable() {
      return UraniumMixinPlugin.states().isOn("menus.gui_size");
   }

   public static void refine(Window window, int whole) {
      Minecraft game = Minecraft.getInstance();
      int option = game.options.guiScale().get();
      if (chosen != 0 && InBetween.whole(chosen) != option) {
         chosen = 0;
         save();
      }

      now = InBetween.exact(chosen, option, whole, game.isEnforceUnicode());
      if (now != whole) {
         window.guiScaledWidth = (int)Math.ceil(window.getWidth() / now);
         window.guiScaledHeight = (int)Math.ceil(window.getHeight() / now);
      }
   }

   public static double now() {
      return now;
   }

   public static void startFrame() {
      drawn = now;
   }

   public static double drawn() {
      return drawn;
   }

   public static boolean isBetween() {
      return drawn != Math.rint(drawn);
   }

   public static int pixel(double place) {
      return (int)Math.ceil(place * drawn - 0.5);
   }

   public static float toPixel(float place) {
      return (float)((pixel(place) - place * drawn) / drawn);
   }

   public static void choose(int parts) {
      Minecraft game = Minecraft.getInstance();
      int percent = parts * 100 / 20;
      chosen = percent % 100 == 0 ? 0 : percent;
      int option = InBetween.whole(percent);
      if (game.options.guiScale().get() == option) {
         game.resizeGui();
      } else {
         game.options.guiScale().set(option);
      }
   }

   public static void save() {
      if (CHOICES.number("gui.size", 0) != chosen) {
         try {
            CHOICES.setNumber("gui.size", chosen);
         } catch (IOException e) {
            Uranium.LOGGER.error("Could not save the size of the GUI", e);
         }
      }
   }
}
