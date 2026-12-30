package dev.uranium.client.report;

import java.util.Arrays;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;

/** view.report_key: one press writes down what is needed to look for a bug. Its frames are the next one, two if F3 is open. */
public final class ReportKey {
   private static final int H = 11;
   private static final KeyMapping KEY = new KeyMapping("key.uranium.report", H, Category.MISC);
   private static boolean picture;
   private static Report report;

   private ReportKey() {
   }

   public static KeyMapping[] with(KeyMapping[] keys) {
      if (Arrays.asList(keys).contains(KEY)) {
         return keys;
      }

      KeyMapping[] more = Arrays.copyOf(keys, keys.length + 1);
      more[keys.length] = KEY;
      return more;
   }

   /** Chat, the lists of players and names over heads stay out of the frames that are kept. */
   public static boolean isPicture() {
      return picture;
   }

   public static void afterFrame() {
      Minecraft game = Minecraft.getInstance();
      if (picture) {
         if (game.level == null || game.player == null) {
            report.giveUp();
            picture = false;
         } else {
            picture = !report.takeFrame();
         }

         if (!picture) {
            report = null;
         }
      }

      boolean pressed = false;

      while (KEY.consumeClick()) {
         pressed = true;
      }

      if (pressed && !picture && game.level != null && game.player != null) {
         report = new Report(game);
         picture = true;
      }
   }
}
