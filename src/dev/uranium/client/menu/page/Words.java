package dev.uranium.client.menu.page;

import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;

public final class Words {
   private static final String LANGUAGE = "uranium.language";
   private static final Set<String> ENGLISH = Set.of("en_us", "en_gb", "en_au", "en_ca", "en_nz");

   private Words() {
   }

   public static boolean areOurs() {
      String language = language();
      return ENGLISH.contains(language) || I18n.get("uranium.language").equals(language);
   }

   public static String of(String key, String game) {
      return areOurs() ? I18n.get(key) : plain(I18n.get(game));
   }

   public static String ours(String key, Object... values) {
      return I18n.get(key, values);
   }

   private static String language() {
      return Minecraft.getInstance().getLanguageManager().getSelected();
   }

   public static String plain(String text) {
      int end = text.endsWith("...") ? text.length() - 3 : text.endsWith("…") ? text.length() - 1 : -1;
      return end < 0 ? text : withoutBlanks(text, end);
   }

   public static String beforeColon(String text) {
      int colon = text.indexOf(':');
      int wide = text.indexOf('：');
      int end = colon < 0 || wide >= 0 && wide < colon ? wide : colon;
      return end < 0 ? text : withoutBlanks(text, end);
   }

   /** The text up to there, without blanks at its end. As a pattern this takes hours for a server's title that is nothing but blanks. */
   private static String withoutBlanks(String text, int end) {
      while (end > 0 && " \t\n\u000B\f\r".indexOf(text.charAt(end - 1)) >= 0) {
         end--;
      }

      return text.substring(0, end);
   }

   public static String afterColon(String text) {
      String[] parts = text.split("[:：]\\s*", 2);
      return parts[parts.length - 1];
   }

   public static String large(String text) {
      return text.toUpperCase(locale());
   }

   public static Locale locale() {
      return Locale.forLanguageTag(language().replace('_', '-'));
   }
}
