package dev.uranium.client.menu.text;

import java.util.ArrayList;
import java.util.List;

public final class Lines {
   private static final String CUT = "...";
   /** A server can send a million letters. Nothing on the screen is as wide as so many, so what is behind them is never measured. */
   private static final int LONGEST_LINE = 1000;
   /** More than any message or rule of a server that somebody reads. */
   private static final int LONGEST_TEXT = 65536;

   private Lines() {
   }

   public static List<String> wrap(String text, int width, TextWidth font) {
      List<String> lines = new ArrayList<>();
      String line = "";

      for (String word : text.split(" ")) {
         String longer = line.isEmpty() ? word : line + " " + word;
         if (fits(longer, width, font)) {
            line = longer;
         } else {
            if (!line.isEmpty()) {
               lines.add(line);
            }

            line = word;

            while (line.length() > 1 && line.length() > line.offsetByCodePoints(0, 1) && !fits(line, width, font)) {
               int end = fitting(line, width, font);
               lines.add(line.substring(0, end));
               line = line.substring(end);
            }
         }
      }

      lines.add(line);
      return lines;
   }

   private static boolean fits(String text, int width, TextWidth font) {
      return text.length() <= LONGEST_LINE && font.of(text) <= width;
   }

   /** The first so many letters, without half a letter at the end. */
   private static String first(String text, int most) {
      return text.length() <= most ? text : text.substring(0, Character.isHighSurrogate(text.charAt(most - 1)) ? most - 1 : most);
   }

   private static int fitting(String text, int width, TextWidth font) {
      int end = text.offsetByCodePoints(0, 1);

      while (end < Math.min(text.length(), LONGEST_LINE - 1) && font.of(text.substring(0, text.offsetByCodePoints(end, 1))) <= width) {
         end = text.offsetByCodePoints(end, 1);
      }

      return end;
   }

   public static List<String> paragraphs(String text, int width, TextWidth font) {
      String shown = text.strip();
      shown = shown.length() <= LONGEST_TEXT ? shown : first(shown, LONGEST_TEXT) + CUT;
      return shown.isEmpty() ? List.of() : shown.lines().flatMap(paragraph -> wrap(paragraph.stripTrailing(), width, font).stream()).toList();
   }

   public static String clip(String whole, int width, TextWidth font) {
      String text = first(whole, LONGEST_LINE);
      if (font.of(text) <= width) {
         return text;
      }

      int end = 0;
      int fits = 0;
      int tooLong = text.codePointCount(0, text.length());

      while (tooLong - fits > 1) {
         int middle = (fits + tooLong) / 2;
         int cut = text.offsetByCodePoints(0, middle);
         if (font.of(text.substring(0, cut).stripTrailing() + "...") <= width) {
            fits = middle;
            end = cut;
         } else {
            tooLong = middle;
         }
      }

      return end == 0 ? "" : text.substring(0, end).stripTrailing() + "...";
   }

   public static String tail(String text, int width, TextWidth font) {
      String shown = text;

      while (!shown.isEmpty() && font.of(shown) > width) {
         shown = shown.substring(shown.offsetByCodePoints(0, 1));
      }

      return shown;
   }
}
