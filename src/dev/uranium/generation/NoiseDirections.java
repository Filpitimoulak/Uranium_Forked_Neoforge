package dev.uranium.generation;

/**
 * Every corner of a noise cell points in one of sixteen directions, which are made of -1, 0 and 1. The game looks up a number for
 * the corner and then an object for the direction. Here both steps are one: a table with the directions of a corner and its
 * neighbour along z, written as two bits for each axis.
 */
public final class NoiseDirections {
	/** The game's sixteen directions. */
	private static final int[][] ALL = {{1, 1, 0}, {-1, 1, 0}, {1, -1, 0}, {-1, -1, 0}, {1, 0, 1}, {-1, 0, 1}, {1, 0, -1}, {-1, 0, -1},
			{0, 1, 1}, {0, -1, 1}, {0, 1, -1}, {0, -1, -1}, {1, 1, 0}, {0, -1, 1}, {-1, 1, 0}, {0, -1, -1}};
	/** Where the bits of the second direction begin. */
	static final int NEIGHBOUR = 6;
	/** The three parts of a direction from its six bits. */
	private static final float[] X = part(0);
	private static final float[] Z = part(1);
	private static final float[] Y = part(2);

	private NoiseDirections() {
	}

	private static float[] part(int place) {
		float[] part = new float[1 << NEIGHBOUR];
		for (int bits = 0; bits < part.length; bits++) {
			part[bits] = bits << 30 - 2 * place >> 30;
		}

		return part;
	}

	/** @param order the shuffled numbers of a noise */
	public static char[] pairs(byte[] order) {
		if (order.length != 256) {
			throw new IllegalArgumentException("A noise needs an order of 256 numbers");
		}

		char[] pairs = new char[256];
		for (int i = 0; i < 256; i++) {
			pairs[i] = (char) (bits(order[i]) | bits(order[i + 1 & 255]) << NEIGHBOUR);
		}

		return pairs;
	}

	private static int bits(int number) {
		int[] direction = ALL[number & 15];
		return direction[0] & 3 | (direction[2] & 3) << 2 | (direction[1] & 3) << 4;
	}

	/**
	 * The noise at a single place.
	 *
	 * @param x       the cell
	 * @param intoX   how far into the cell the place is
	 * @param within  the same for the height, but rounded, if the noise does that
	 */
	public static float sample(byte[] order, char[] pairs, int x, int y, int z, float intoX, float within, float intoZ, float smoothX, float smoothY, float smoothZ) {
		int left = order[x & 255] + y;
		int right = order[x + 1 & 255] + y;
		int a = pairs[order[left & 255] + z & 255];
		int b = pairs[order[right & 255] + z & 255];
		int c = pairs[order[left + 1 & 255] + z & 255];
		int d = pairs[order[right + 1 & 255] + z & 255];
		float beyondX = intoX - 1.0F;
		float above = within - 1.0F;
		float beyondZ = intoZ - 1.0F;
		float near = lerp(smoothY, lerp(smoothX, dot(a & 63, intoX, within, intoZ), dot(b & 63, beyondX, within, intoZ)), lerp(smoothX, dot(c & 63, intoX, above, intoZ), dot(d & 63, beyondX, above, intoZ)));
		float far = lerp(smoothY, lerp(smoothX, dot(a >> NEIGHBOUR, intoX, within, beyondZ), dot(b >> NEIGHBOUR, beyondX, within, beyondZ)),
				lerp(smoothX, dot(c >> NEIGHBOUR, intoX, above, beyondZ), dot(d >> NEIGHBOUR, beyondX, above, beyondZ)));
		return lerp(smoothZ, near, far);
	}

	private static float dot(int bits, float x, float y, float z) {
		return X[bits] * x + Y[bits] * y + Z[bits] * z;
	}

	static float lerp(float part, float from, float to) {
		return from + part * (to - from);
	}
}
