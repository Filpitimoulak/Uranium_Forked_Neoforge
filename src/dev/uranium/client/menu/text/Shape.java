package dev.uranium.client.menu.text;

/** A small picture with only two colours: which pixels are lit. Row by row from the top left. */
public record Shape(int width, int height, boolean[] lit) {
	public static Shape box(int width, int height) {
		boolean[] lit = new boolean[width * height];
		java.util.Arrays.fill(lit, true);
		return new Shape(width, height, lit);
	}

	/** @param rows {@code #} is lit, everything else is not */
	public static Shape of(String... rows) {
		int width = rows[0].length();
		boolean[] lit = new boolean[width * rows.length];
		for (int y = 0; y < rows.length; y++) {
			for (int x = 0; x < width; x++) {
				lit[y * width + x] = rows[y].charAt(x) == '#';
			}
		}

		return new Shape(width, rows.length, lit);
	}

	public boolean isLit(int x, int y) {
		return this.lit[y * this.width + x];
	}
}
