package dev.uranium.client.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import org.jspecify.annotations.Nullable;

/** One line of F3 and what was worked out for it. It stands for its own letters in the order they are drawn. */
final class KeptLine implements FormattedCharSequence {
   /** The same words can stand in several places at once, "On" for example. */
   private static final int PLACES = 16;
   private final Words words;
   private int width = -1;
   private @Nullable FormattedCharSequence order;
   private KeptLetters[] places = new KeptLetters[1];
   private int count;
   private int next;

   KeptLine(Words words) {
      this.words = words;
   }

   Words words() {
      return this.words;
   }

   /** -1: not measured yet. */
   int width() {
      return this.width;
   }

   int width(int width) {
      return this.width = width;
   }

   boolean hasOrder() {
      return this.order != null;
   }

   KeptLine order(FormattedCharSequence order) {
      this.order = order;
      return this;
   }

   @Override
   public boolean accept(FormattedCharSink output) {
      return this.order.accept(output);
   }

   KeptLetters at(Font game, int x, int y, int color, boolean shadow, boolean empty, int background) {
      for (int i = 0; i < this.count; i++) {
         if (this.places[i].isAt(x, y, color, shadow, empty, background)) {
            return this.places[i];
         }
      }

      KeptLetters letters = new KeptLetters(game.prepareText(this.order, x, y, color, shadow, empty, background), x, y, color, shadow, empty, background);
      if (this.count < PLACES) {
         if (this.count == this.places.length) {
            this.places = java.util.Arrays.copyOf(this.places, this.count * 2);
         }

         this.places[this.count++] = letters;
      } else {
         this.places[this.next] = letters;
         this.next = (this.next + 1) % PLACES;
      }

      return letters;
   }
}
