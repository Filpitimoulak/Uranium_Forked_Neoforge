package dev.uranium.client.hud;

import dev.uranium.Uranium;
import dev.uranium.client.mixin.view.debug_text.FontAccessor;
import dev.uranium.compat.Additions;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import org.jspecify.annotations.Nullable;

/**
 * view.debug_text: the lines of F3. Width, order of the letters, letters and corners of a line stay for as long as F3 shows the same words in the same
 * styles. Asked are the words themselves, in every frame, so nothing has to say that a line has changed. Everything goes when a font is read anew
 * (resource pack, options of the font) or the language changes; place, colour and size belong to what a line's letters are found by.
 * Only the render thread comes here.
 */
public final class KeptText {
   /** So many new lines, then those that nobody asked for since the last time are forgotten. */
   static final int MOST = 512;
   private static boolean resting;
   private static @Nullable Boolean fontsAreTheGames;
   /** Counts how often letters were made anew. */
   private static int fonts;
   private static int knownFonts;
   private static @Nullable Language language;
   private static @Nullable KeptFont font;
   private static Map<Words, KeptLine> lines = new HashMap<>();
   private static Map<Words, KeptLine> older = new HashMap<>();
   private static final Words ASKED = new Words();

   private KeptText() {
   }

   /** Only between two frames. */
   public static void use(boolean on) {
      resting = !on;
      forget();
   }

   public static void fontsChanged() {
      fonts++;
   }

   public static void forget() {
      if (font != null) {
         font = null;
         lines = new HashMap<>();
         older = new HashMap<>();
      }
   }

   /** The font for one group of F3: one that remembers, or the game's own if this part has to stay out of it. */
   public static Font fontFor(Font game) {
      if (resting || game.getClass() != Font.class || !fontsAreTheGames()) {
         return game;
      }

      Language now = Language.getInstance();
      if (font == null || font.game() != game || knownFonts != fonts || language != now) {
         forget();
         font = new KeptFont(game, ((FontAccessor)game).uranium$provider());
         knownFonts = fonts;
         language = now;
      }

      font.startGroup();
      return font;
   }

   /** What another mod changes about letters may depend on anything, on the time for example. Then every line is made anew, as in the game. */
   private static boolean fontsAreTheGames() {
      if (fontsAreTheGames == null) {
         fontsAreTheGames = !changesLetters(Font.class)
            && !changesLetters(StringSplitter.class)
            && !changesLetters(BakedSheetGlyph.class)
            && !changesLetters(GuiTextRenderState.class);

         for (Class<?> inner : Font.class.getDeclaredClasses()) {
            fontsAreTheGames &= !changesLetters(inner);
         }

         if (!fontsAreTheGames) {
            Uranium.LOGGER.info("Another mod changes how letters are drawn, so view.debug_text does nothing");
         }
      }

      return fontsAreTheGames;
   }

   private static boolean changesLetters(Class<?> type) {
      return Additions.byOthers(type);
   }

   static @Nullable KeptLine line(String text) {
      return ASKED.read(text) ? find() : null;
   }

   static @Nullable KeptLine line(FormattedText text) {
      return ASKED.read(text) ? find() : null;
   }

   private static KeptLine find() {
      KeptLine line = lines.get(ASKED);
      if (line == null) {
         line = older.remove(ASKED);
         Words words = line == null ? ASKED.copy() : line.words();
         if (line == null) {
            line = new KeptLine(words);
         }

         if (lines.size() >= MOST) {
            older = lines;
            lines = new HashMap<>();
         }

         lines.put(words, line);
      }

      return line;
   }

   /** For tests. */
   public static int size() {
      return lines.size() + older.size();
   }
}
