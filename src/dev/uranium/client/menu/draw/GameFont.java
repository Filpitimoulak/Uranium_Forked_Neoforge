package dev.uranium.client.menu.draw;

import dev.uranium.Uranium;
import dev.uranium.client.menu.text.MenuFont;
import dev.uranium.client.menu.text.TextWidth;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * Measures texts. A text with letters that the menus don't have is written by the game, which takes the missing ones from its own
 * font.
 */
public final class GameFont implements TextWidth {
	private static final Style STYLE = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath(Uranium.ID, "menu")));
	/** Behind each letter the game leaves one empty pixel. */
	private static final int GAP = 1;
	private static final int MOST_LINES = 500;

	private final MenuFont letters;
	private final Font game;
	private final Map<String, FormattedCharSequence> lines = new HashMap<>();

	public GameFont(MenuFont letters, Font game) {
		this.letters = letters;
		this.game = game;
	}

	Font game() {
		return this.game;
	}

	/** The text the way the game wants it, also from right to left. */
	FormattedCharSequence line(String text) {
		FormattedCharSequence line = this.lines.get(text);
		if (line == null) {
			if (this.lines.size() >= MOST_LINES) {
				this.lines.clear();
			}

			line = Component.literal(text).setStyle(STYLE).getVisualOrderText();
			this.lines.put(text, line);
		}

		return line;
	}

	@Override
	public int of(String text) {
		return this.letters.canWrite(text) ? this.letters.of(text) : Math.max(0, this.game.width(this.line(text)) - GAP);
	}
}
