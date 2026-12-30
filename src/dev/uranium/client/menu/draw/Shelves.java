package dev.uranium.client.menu.draw;

import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;

/** Finds free places for pictures in a large square. Pictures of about the same height stand next to each other. */
public final class Shelves {
	public static final int NO_ROOM = -1;
	/** Shelves have heights that are a multiple of this. */
	private static final int STEP = 8;
	/** One empty pixel between pictures. */
	private static final int GAP = 1;

	private static final class Shelf {
		private final int y;
		private int used;

		private Shelf(int y) {
			this.y = y;
		}
	}

	private final int size;
	private final Int2ObjectAVLTreeMap<Shelf> open = new Int2ObjectAVLTreeMap<>();
	private int nextShelf;

	public Shelves(int size) {
		this.size = size;
	}

	/** Returns {@code y << 16 | x}, or {@link #NO_ROOM}. */
	public int place(int width, int height) {
		int needed = (height + GAP + STEP - 1) / STEP * STEP;
		Shelf shelf = this.open.get(needed);
		if (shelf == null || shelf.used + width > this.size) {
			if (width > this.size || this.nextShelf + needed > this.size) {
				return NO_ROOM;
			}

			shelf = new Shelf(this.nextShelf);
			this.open.put(needed, shelf);
			this.nextShelf += needed;
		}

		int place = shelf.y << 16 | shelf.used;
		shelf.used += width + GAP;
		return place;
	}

	public void clear() {
		this.open.clear();
		this.nextShelf = 0;
	}
}
