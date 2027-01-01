package dev.uranium.client.view;

import java.util.Arrays;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;

public final class Zoom {
   private static final KeyMapping KEY = new KeyMapping("key.uranium.zoom", 6, Category.MISC);
   private static final double LONGEST_FRAME = 0.1;
   private static final Lens LENS = new Lens();
   private static long last;
   private static double forced;

   private Zoom() {
   }

   public static KeyMapping[] with(KeyMapping[] keys) {
      if (Arrays.asList(keys).contains(KEY)) {
         return keys;
      }

      KeyMapping[] more = Arrays.copyOf(keys, keys.length + 1);
      more[keys.length] = KEY;
      return more;
   }

   public static float angle(float degrees) {
      long now = System.nanoTime();
      if (forced > 0.0) {
         LENS.put(forced);
      } else {
         LENS.pass(Math.min((now - last) / 1.0E9, 0.1), isHeld());
      }

      last = now;
      return LENS.angle(degrees);
   }

   public static float handAngle(float degrees) {
      return LENS.angle(degrees);
   }

   public static void hold(double times) {
      forced = times;
   }

   public static boolean isHeldWith(KeyMapping other) {
      return KEY.same(other) && isHeld();
   }

   private static boolean isHeld() {
      Minecraft minecraft = Minecraft.getInstance();
      return KEY.isDown() && minecraft.player != null && minecraft.gui.screen() == null && minecraft.gui.overlay() == null;
   }

   public static double times() {
      return LENS.times();
   }

   public static boolean isZooming() {
      return LENS.times() > 1.0;
   }

   /** How far away the screen would be, in halves of its height, in the field of view the player has set. What the game does to it while one runs, flies or joins is left out. */
   public static double usual() {
      return 1.0 / Math.tan(Math.toRadians(Minecraft.getInstance().options.fov().get().intValue()) / 2.0);
   }

   public static double times(double scale) {
      return Lens.times(Math.abs(scale), Minecraft.getInstance().options.fov().get().intValue(), LENS.times());
   }

   public static boolean scroll(double notches) {
      if (!isHeld()) {
         return false;
      }

      LENS.turn(notches);
      return true;
   }
}
