package dev.uranium.client.menu.widget;

/** Makes small pictures of skins and capes, and brings old skins into today's shape. */
public final class SkinPictures {
	private static final int SIZE = 64;
	private static final int OLD_HEIGHT = 32;
	private static final int ICON = 16;
	private static final int CAPE_WIDTH = 10;
	private static final int LARGEST_CAPE = 1024;
	private static final int WINGS_LEFT = 22;
	private static final int WINGS_RIGHT = 46;
	private static final int WINGS_HEIGHT = 22;

	private SkinPictures() {
	}

	/** The face with the hat over it, 16 by 16. */
	public static Picture face(Picture skin) {
		int[] icon = new int[ICON * ICON];
		for (int i = 0; i < icon.length; i++) {
			int x = i % ICON / 2;
			int y = i / ICON / 2;
			int hat = skin.argb()[(8 + y) * SIZE + 40 + x];
			icon[i] = over(hat, skin.argb()[(8 + y) * SIZE + 8 + x]);
		}

		return new Picture(ICON, ICON, icon);
	}

	private static int over(int top, int below) {
		int alpha = top >>> 24;
		int result = Math.max(alpha, below >>> 24) << 24;
		for (int shift = 0; shift < 24; shift += 8) {
			result |= ((top >> shift & 255) * alpha + (below >> shift & 255) * (255 - alpha) + 127) / 255 << shift;
		}

		return result;
	}

	/** The side of a cape that others see, 10 by 16 in the middle of 16 by 16. */
	public static Picture capeFront(Picture cape) {
		int scale = cape.width() / SIZE;
		int[] icon = new int[ICON * ICON];
		for (int y = 0; y < ICON; y++) {
			for (int x = 0; x < CAPE_WIDTH; x++) {
				icon[y * ICON + 3 + x] = cape.argb()[((1 + y) * scale + scale / 2) * cape.width() + (1 + x) * scale + scale / 2];
			}
		}

		return new Picture(ICON, ICON, icon);
	}

	/** Skins for arms of three pixels leave the last column of the arm empty. */
	public static boolean isSlim(Picture skin) {
		return skin.argb()[20 * SIZE + 54] >>> 24 == 0;
	}

	/** Whether a picture has the shape of a skin. */
	public static boolean isSkin(int width, int height) {
		return width == SIZE && (height == SIZE || height == OLD_HEIGHT);
	}

	/** Whether a picture has the shape of a cape. Larger ones have more detail. */
	public static boolean isCape(int width, int height) {
		return width >= SIZE && width <= LARGEST_CAPE && width % SIZE == 0 && height * 2 == width;
	}

	/** Whether the wings of an elytra are painted on a cape. They are on the same picture, to the right of the cape itself. */
	public static boolean hasWings(Picture cape) {
		int scale = cape.width() / SIZE;
		for (int y = 0; y < WINGS_HEIGHT * scale; y++) {
			for (int x = WINGS_LEFT * scale; x < WINGS_RIGHT * scale; x++) {
				if (cape.argb()[y * cape.width() + x] >>> 24 != 0) {
					return true;
				}
			}
		}

		return false;
	}
}
