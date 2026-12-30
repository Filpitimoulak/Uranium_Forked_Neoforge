package dev.uranium.client.developer;

import dev.uranium.Uranium;
import dev.uranium.client.distant.DistantLand;
import dev.uranium.client.menu.page.MenuStyle;
import dev.uranium.client.menu.page.Menus;
import dev.uranium.client.menu.paint.Canvas;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

public final class Overlay {
   private static final int MARGIN = 6;
   private static final int LINE = 11;
   private static final int BARS = 240;
   private static final int TALLEST = 30;
   private static final double TIMES = 4.0;
   private static final double LEAST = 8.0;
   private static final double SHADE = 0.62;
   private static final long NANOS_BETWEEN_LOOKS = 250000000L;
   private static boolean showsTimes;
   private static boolean showsLand;
   private static boolean broken;
   private static long lookedAt;
   private static Meter.Speed second = Meter.Speed.NONE;
   private static Meter.Speed seconds = Meter.Speed.NONE;
   private static List<String> land = List.of();

   private Overlay() {
   }

   public static boolean showsTimes() {
      return showsTimes;
   }

   public static void showTimes(boolean show) {
      showsTimes = show;
      Meter.turn(show || Director.isBusy());
   }

   public static boolean showsLand() {
      return showsLand;
   }

   public static void showLand(boolean show) {
      showsLand = show;
   }

   public static void draw(GuiGraphicsExtractor graphics) {
      boolean show = !Director.title().isEmpty();
      if (!broken && (show || showsTimes || showsLand) && Minecraft.getInstance().gui.screen() == null) {
         Meter.turn(true);
         look();

         try {
            Menus.get().draw(graphics, canvas -> {
               int bottom = graphics.guiHeight() - 6;
               if (show || showsTimes) {
                  bottom = times(canvas, bottom);
               }

               if (showsLand) {
                  for (int i = land.size() - 1; i >= 0; i--) {
                     bottom -= 11;
                     line(canvas, land.get(i), 6, bottom, 6929748);
                  }
               }

               if (show) {
                  line(canvas, Director.title(), 6, 6, 6487869);
                  line(canvas, Director.line(), 6, 17, 13041588);
               }
            });
         } catch (RuntimeException e) {
            broken = true;
            Uranium.LOGGER.error("Could not draw the numbers of the developer menu", e);
         }
      }
   }

   private static void look() {
      long now = System.nanoTime();
      if (now - lookedAt >= 250000000L) {
         lookedAt = now;
         second = Meter.since(Meter.ago(1.0));
         seconds = Meter.since(Meter.ago(5.0));
         if (showsLand) {
            land = land();
         }
      }
   }

   /** The same lines for a report, also if they aren't shown. */
   public static List<String> landNumbers() {
      List<String> lines = land();
      // The card only counts its rectangles while the lines are shown.
      return showsLand || lines.size() < 2 ? lines : lines.subList(0, 1);
   }

   private static List<String> land() {
      List<String> lines = new ArrayList<>();
      if (!DistantLand.isOn()) {
         return List.of(I18n.get("uranium.developer.land.off"));
      }

      DistantLand.Progress progress = DistantLand.progress();
      lines.add(
         I18n.get(
            "uranium.developer.land.pieces",
            String.format(Locale.ROOT, "%,d", progress.pieces()),
            String.format(Locale.ROOT, "%,d", progress.missing()),
            String.format(Locale.ROOT, "%,d", progress.simple())
         )
      );
      lines.add(I18n.get("uranium.developer.land.memory", DistantLand.megabytes(), String.format(Locale.ROOT, "%,d", DistantLand.quads())));
      return lines;
   }

   private static int times(Canvas canvas, int bottom) {
      int top = bottom - 30;
      canvas.fill(4, top - 2, 244, 34, 0, 0.62);
      double most = second.fps() > 0.0 ? Math.max(8.0, 4000.0 / second.fps()) : 8.0;

      for (int i = 0; i < 240; i++) {
         double millis = Meter.back(239 - i);
         int tall = (int)Math.clamp(Math.ceil(millis / most * 30.0), 0.0, 30.0);
         boolean slow = second.fps() > 0.0 && millis > 2000.0 / second.fps() && millis > 4.0;
         canvas.fill(6 + i, bottom - tall, 1, tall, slow ? 16777215 : ours(6487869, 8421504), slow ? 1.0 : 0.8);
      }

      int y = top - 2 - 11;
      line(
         canvas,
         I18n.get("uranium.developer.fps", Math.round(second.fps()), Math.round(seconds.low()), String.format(Locale.ROOT, "%.1f", seconds.worst())),
         6,
         y,
         13041588
      );
      return y - 2;
   }

   /** No green when the player has Minecraft's menus. */
   private static int ours(int green, int plain) {
      return MenuStyle.isUranium() ? green : plain;
   }

   private static void line(Canvas canvas, String text, int x, int y, int green) {
      if (!text.isEmpty()) {
         int color = ours(green, 14737632);
         canvas.fill(x - 2, y - 2, canvas.font().of(text) + 4, 11, 0, 0.62);
         canvas.text(text, x, y, color, 1.0);
      }
   }
}
