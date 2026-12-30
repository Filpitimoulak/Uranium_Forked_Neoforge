package dev.uranium.client.menu.text;

import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/**
 * A line of large letters that are lit one by one: the title of a screen or the logo.
 *
 * @param letters null where there is a space
 * @param left    where each letter starts, in GUI pixels from the start of the line
 * @param cell    how many GUI pixels one pixel of a letter is wide
 */
public record Lettering(@Nullable Shape[] letters, int[] left, int cell, int width) {
	private static final int TITLE_CELL = 2;
	private static final int TITLE_GAP = 4;
	private static final int LOGO_CELL = 4;
	private static final int LOGO_GAP = 12;

	/** Null if the menus don't have all the letters. Then the game's own font has to write the title. */
	public static @Nullable Lettering title(String text, MenuFont font) {
		if (!font.canWrite(text)) {
			return null;
		}

		Shape[] shapes = new Shape[text.length()];
		Arrays.setAll(shapes, i -> font.letter(text.charAt(i)));
		Lettering line = line(shapes, TITLE_CELL, TITLE_GAP);
		for (int i = 0; i < shapes.length; i++) {
			if (text.charAt(i) == ' ') {
				line.letters[i] = null;
			}
		}

		return line;
	}

	/** Cuts the letters out of a picture of the finished word, which has an empty column between two letters. */
	public static Lettering logo(MenuFont.Sheet picture, int width, int height) {
		java.util.List<Shape> letters = new java.util.ArrayList<>();
		int columns = width / LOGO_CELL;
		int rows = height / LOGO_CELL;
		for (int x = 0; x < columns; x++) {
			int start = x;
			while (x < columns && hasInk(picture, x, rows)) {
				x++;
			}

			if (x > start) {
				int letterWidth = x - start;
				boolean[] lit = new boolean[letterWidth * MenuFont.CELL];
				for (int i = 0; i < letterWidth * rows; i++) {
					lit[i] = picture.isLit((start + i % letterWidth) * LOGO_CELL, i / letterWidth * LOGO_CELL);
				}

				letters.add(new Shape(letterWidth, MenuFont.CELL, lit));
			}
		}

		return line(letters.toArray(Shape[]::new), LOGO_CELL, LOGO_GAP);
	}

	private static boolean hasInk(MenuFont.Sheet picture, int column, int rows) {
		for (int y = 0; y < rows; y++) {
			if (picture.isLit(column * LOGO_CELL, y * LOGO_CELL)) {
				return true;
			}
		}

		return false;
	}

	private static Lettering line(Shape[] letters, int cell, int gap) {
		int[] left = new int[letters.length];
		int x = 0;
		for (int i = 0; i < letters.length; i++) {
			left[i] = x;
			x += letters[i].width() * cell + gap;
		}

		return new Lettering(letters, left, cell, x - gap);
	}

	public int count() {
		return this.letters.length;
	}

	public int widthOf(int letter) {
		Shape shape = this.letters[letter];
		return shape == null ? 0 : shape.width() * this.cell;
	}

	public int height() {
		return MenuFont.CELL * this.cell;
	}
}
