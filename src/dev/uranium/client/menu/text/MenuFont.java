package dev.uranium.client.menu.text;

import org.jspecify.annotations.Nullable;

/** The letters of the menus. Their shapes come from the picture that the game's own font {@code uranium:menu} is made of. */
public final class MenuFont implements TextWidth {
	/** Each letter has a square of this size in the picture. */
	public static final int CELL = 8;
	private static final int GAP = 1;
	private static final int SPACE_WIDTH = 3;
	/** The same order as in {@code font/menu.json}. */
	static final String[] SHEET = {
			"0123456789ABCDEF",
			"GHIJKLMNOPQRSTUV",
			"WXYZabcdefghijkl",
			"mnopqrstuvwxyz:.",
			",-+%/()&'!?<>[]ñ",
			"çêü"
	};

	/** Which pixels of the font's picture are lit. */
	@FunctionalInterface
	public interface Sheet {
		boolean isLit(int x, int y);
	}

	private final @Nullable Shape[] letters = new Shape[256];

	public MenuFont(Sheet sheet) {
		for (int row = 0; row < SHEET.length; row++) {
			for (int column = 0; column < SHEET[row].length(); column++) {
				this.letters[SHEET[row].charAt(column)] = read(sheet, column * CELL, row * CELL);
			}
		}

		this.letters[' '] = new Shape(SPACE_WIDTH, CELL, new boolean[SPACE_WIDTH * CELL]);
	}

	private static Shape read(Sheet sheet, int left, int top) {
		int width = 1;
		for (int x = 0; x < CELL; x++) {
			for (int y = 0; y < CELL; y++) {
				if (sheet.isLit(left + x, top + y)) {
					width = x + 1;
				}
			}
		}

		boolean[] lit = new boolean[width * CELL];
		for (int i = 0; i < lit.length; i++) {
			lit[i] = sheet.isLit(left + i % width, top + i / width);
		}

		return new Shape(width, CELL, lit);
	}

	/** Null if the menus have no letter of their own for this one. */
	public @Nullable Shape letter(char c) {
		return c < 256 ? this.letters[c] : null;
	}

	/** Whether the whole text can be written with these letters. */
	public boolean canWrite(String text) {
		for (int i = 0; i < text.length(); i++) {
			if (this.letter(text.charAt(i)) == null) {
				return false;
			}
		}

		return true;
	}

	@Override
	public int of(String text) {
		int width = 0;
		for (int i = 0; i < text.length(); i++) {
			width += this.known(text.charAt(i)).width() + GAP;
		}

		return Math.max(0, width - GAP);
	}

	/** A letter that is missing counts as a question mark. */
	private Shape known(char c) {
		Shape letter = this.letter(c);
		return letter == null ? this.letters['?'] : letter;
	}

	/** The whole text as one shape. Its glow is baked from this. */
	public Shape shape(String text) {
		int width = Math.max(1, this.of(text));
		boolean[] lit = new boolean[width * CELL];
		int left = 0;
		for (int i = 0; i < text.length(); i++) {
			Shape letter = this.known(text.charAt(i));
			for (int y = 0; y < CELL; y++) {
				System.arraycopy(letter.lit(), y * letter.width(), lit, y * width + left, letter.width());
			}

			left += letter.width() + GAP;
		}

		return new Shape(width, CELL, lit);
	}
}
