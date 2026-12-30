package dev.uranium.client.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

/** The game's font, which it asks for everything it doesn't know yet. */
public final class KeptFont extends Font {
   private final Font game;
   /** Values of one group in the order in which they were measured. They are drawn in the same order, so none is read twice. */
   private FormattedText[] measured = new FormattedText[16];
   private @Nullable KeptLine[] found = new KeptLine[16];
   private int count;
   private int drawn;

   KeptFont(Font game, Provider provider) {
      super(provider);
      this.game = game;
   }

   Font game() {
      return this.game;
   }

   void startGroup() {
      java.util.Arrays.fill(this.measured, 0, this.count, null);
      java.util.Arrays.fill(this.found, 0, this.count, null);
      this.count = 0;
      this.drawn = 0;
   }

   private @Nullable KeptLine line(FormattedText text) {
      for (int i = this.drawn; i < this.count && i < this.drawn + 2; i++) {
         if (this.measured[i] == text) {
            this.drawn = i;
            return this.found[i];
         }
      }

      return KeptText.line(text);
   }

   @Override
   public int width(@Nullable String text) {
      KeptLine line = text == null ? null : KeptText.line(text);
      if (line == null) {
         return this.game.width(text);
      }

      return line.width() >= 0 ? line.width() : line.width(this.game.width(text));
   }

   @Override
   public int width(FormattedText text) {
      KeptLine line = KeptText.line(text);
      if (this.count == this.measured.length) {
         this.measured = java.util.Arrays.copyOf(this.measured, this.count * 2);
         this.found = java.util.Arrays.copyOf(this.found, this.count * 2);
      }

      this.measured[this.count] = text;
      this.found[this.count++] = line;
      if (line == null) {
         return this.game.width(text);
      }

      return line.width() >= 0 ? line.width() : line.width(this.game.width(text));
   }

   @Override
   public int width(FormattedCharSequence text) {
      return this.game.width(text);
   }

   /** Null: the game has to do it. */
   public @Nullable FormattedCharSequence order(String text) {
      KeptLine line = KeptText.line(text);
      return line == null || line.hasOrder() ? line : line.order(Language.getInstance().getVisualOrder(FormattedText.of(text)));
   }

   public @Nullable FormattedCharSequence order(net.minecraft.network.chat.Component text) {
      KeptLine line = this.line(text);
      return line == null || line.hasOrder() ? line : line.order(text.getVisualOrderText());
   }

   @Override
   public PreparedText prepareText(FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int background) {
      return text instanceof KeptLine line && x == (int)x && y == (int)y
         ? line.at(this.game, (int)x, (int)y, color, shadow, empty, background)
         : this.game.prepareText(text, x, y, color, shadow, empty, background);
   }

   @Override
   public PreparedText prepareText(String text, float x, float y, int color, boolean shadow, int background) {
      return this.game.prepareText(text, x, y, color, shadow, background);
   }
}
