package dev.uranium.client.menu.page;

import dev.uranium.Uranium;
import dev.uranium.mixin.UraniumMixinPlugin;
import dev.uranium.module.MenuChoice;
import dev.uranium.module.ModuleStates;
import java.io.IOException;

/** Uranium's menus or Minecraft's. With Minecraft's, every hook of the menus steps aside, so it can be changed in the running game. */
public final class MenuStyle {
   private static final ModuleStates STATES = UraniumMixinPlugin.states();
   private static boolean uranium = isLoaded() && STATES.menus().isUranium();

   private MenuStyle() {
   }

   private static boolean isLoaded() {
      return STATES.isOn(MenuChoice.PART);
   }

   public static boolean isUranium() {
      return uranium;
   }

   /** What the player gets now or after the next start. */
   public static boolean isUraniumChosen() {
      return STATES.menus().isUranium() && (uranium || canBeUranium());
   }

   /** False next to a mod that changes the same parts of the game. */
   public static boolean canBeUranium() {
      return isLoaded() || STATES.isOnByItself(MenuChoice.PART) || STATES.next(MenuChoice.PART).on();
   }

   /** Only on the way from a game that started without Uranium's menus. */
   public static boolean needsRestart() {
      return !isLoaded() && STATES.menus().isUranium() && canBeUranium();
   }

   public static void choose(boolean wanted) {
      uranium = wanted && isLoaded();

      try {
         STATES.menus().choose(wanted);
      } catch (IOException e) {
         Uranium.LOGGER.error("Could not save the choice for the menus", e);
      }
   }
}
