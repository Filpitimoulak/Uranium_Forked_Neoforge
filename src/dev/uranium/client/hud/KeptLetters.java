package dev.uranium.client.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.EmptyArea;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jspecify.annotations.Nullable;

/** The letters of a line at one place. From the second frame on, letters next to each other from the same picture are handed on as one. */
final class KeptLetters implements Font.PreparedText, Font.GlyphVisitor {
   private final Font.PreparedText game;
   private final @Nullable ScreenRectangle bounds;
   private final int x;
   private final int y;
   private final int color;
   private final boolean shadow;
   private final boolean empty;
   private final int background;
   private boolean seen;
   private @Nullable List<TextRenderable> joined;

   KeptLetters(Font.PreparedText game, int x, int y, int color, boolean shadow, boolean empty, int background) {
      this.game = game;
      this.bounds = game.bounds();
      this.x = x;
      this.y = y;
      this.color = color;
      this.shadow = shadow;
      this.empty = empty;
      this.background = background;
   }

   boolean isAt(int x, int y, int color, boolean shadow, boolean empty, int background) {
      return this.x == x && this.y == y && this.color == color && this.shadow == shadow && this.empty == empty && this.background == background;
   }

   @Override
   public @Nullable ScreenRectangle bounds() {
      return this.bounds;
   }

   @Override
   public void visit(Font.GlyphVisitor visitor) {
      if (!this.seen || this.empty) {
         // most lines that change are never seen again, they don't pay for being kept
         this.seen = true;
         this.game.visit(visitor);
         return;
      }

      if (this.joined == null) {
         this.joined = new ArrayList<>();
         this.game.visit(this);
      }

      for (TextRenderable part : this.joined) {
         visitor.acceptRenderable(part);
      }
   }

   @Override
   public void acceptRenderable(TextRenderable letter) {
      // Letters of another mod's making stay alone, they may look different each time.
      if (letter.getClass().getEnclosingClass() != BakedSheetGlyph.class) {
         this.joined.add(letter);
      } else if (this.joined.isEmpty() || !(this.joined.getLast() instanceof JoinedLetters last) || !last.add(letter)) {
         this.joined.add(new JoinedLetters(letter));
      }
   }

   @Override
   public void acceptEmptyArea(EmptyArea empty) {
      throw new IllegalStateException("nobody asked for empty areas");
   }
}
