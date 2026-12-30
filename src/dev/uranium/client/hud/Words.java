package dev.uranium.client.hud;

import java.util.Arrays;
import java.util.Optional;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Unit;

/** The words of a text and their styles, one after the other: exactly what the game reads of a text when it measures, orders and draws it. */
final class Words implements FormattedText.StyledContentConsumer<Unit> {
   /** A line with more letters isn't kept. The names of tags come from the server and can have 32,767 each, and some hundred kept lines of them would fill the memory. */
   static final int MOST_LETTERS = 1000;
   private String[] texts;
   private Style[] styles;
   private int count;
   private int letters;
   private boolean steady;

   Words() {
      this(new String[8], new Style[8], 0);
   }

   private Words(String[] texts, Style[] styles, int count) {
      this.texts = texts;
      this.styles = styles;
      this.count = count;
   }

   /** False for what isn't the same in every frame although the words are: letters that change all the time, and pictures of blocks or players among them. And for very long ones. */
   boolean read(String text) {
      this.count = 0;
      this.letters = 0;
      this.steady = true;
      this.accept(Style.EMPTY, text);
      return this.steady;
   }

   boolean read(FormattedText text) {
      this.count = 0;
      this.letters = 0;
      this.steady = true;
      text.visit(this, Unit.INSTANCE, Style.EMPTY);
      return this.steady;
   }

   @Override
   public Optional<Unit> accept(Style style, String text) {
      this.letters += text.length();
      if (this.letters > MOST_LETTERS || style.isObfuscated() || !(style.getFont() instanceof FontDescription.Resource) || hidesLetters(text)) {
         this.steady = false;
         return FormattedText.STOP_ITERATION;
      }

      if (this.count == this.texts.length) {
         this.texts = Arrays.copyOf(this.texts, this.count * 2);
         this.styles = Arrays.copyOf(this.styles, this.count * 2);
      }

      this.texts[this.count] = text;
      this.styles[this.count++] = style;
      return Optional.empty();
   }

   /** The old code for letters that change all the time. */
   private static boolean hidesLetters(String text) {
      for (int at = text.indexOf('\u00a7'); at >= 0 && at + 1 < text.length(); at = text.indexOf('\u00a7', at + 1)) {
         if ((text.charAt(at + 1) | 32) == 'k') {
            return true;
         }
      }

      return false;
   }

   Words copy() {
      return new Words(Arrays.copyOf(this.texts, this.count), Arrays.copyOf(this.styles, this.count), this.count);
   }

   @Override
   public boolean equals(Object other) {
      if (!(other instanceof Words words) || words.count != this.count) {
         return false;
      }

      for (int i = 0; i < this.count; i++) {
         if (!this.texts[i].equals(words.texts[i]) || !this.styles[i].equals(words.styles[i])) {
            return false;
         }
      }

      return true;
   }

   @Override
   public int hashCode() {
      int hash = this.count;

      for (int i = 0; i < this.count; i++) {
         hash = 31 * hash + this.texts[i].hashCode();
      }

      return hash;
   }
}
