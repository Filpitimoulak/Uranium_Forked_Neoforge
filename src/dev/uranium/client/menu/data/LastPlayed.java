package dev.uranium.client.menu.data;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

public final class LastPlayed {
   private LastPlayed() {
   }

   public static String text(long millis, ZonedDateTime now, Locale locale, LastPlayed.@Nullable Words words) {
      LocalDate day = Instant.ofEpochMilli(millis).atZone(now.getZone()).toLocalDate();
      LocalDate today = now.toLocalDate();
      if (words != null && day.equals(today)) {
         return words.today;
      } else {
         return words != null && day.equals(today.minusDays(1L)) ? words.yesterday : date(day, day.getYear() == today.getYear() ? "MMMd" : "yMMMd", locale);
      }
   }

   private static String date(LocalDate day, String pattern, Locale locale) {
      try {
         return DateTimeFormatter.ofLocalizedPattern(pattern).withLocale(locale).format(day);
      } catch (IllegalArgumentException | DateTimeException e) {
         return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(day);
      }
   }

   public record Words(String today, String yesterday) {
   }
}
