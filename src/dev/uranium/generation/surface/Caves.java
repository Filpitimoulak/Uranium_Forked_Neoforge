package dev.uranium.generation.surface;

import net.minecraft.world.level.chunk.CarvingMask;
import org.jspecify.annotations.Nullable;

/** Where the carvers dug through one column of a chunk. It is asked from the top down. */
final class Caves {
	private static final int NONE = Integer.MIN_VALUE;

	private @Nullable CarvingMask mask;
	private long[] bits = {};
	private int first;
	private int minY;
	private int maxY;
	/** The next carved block, as long as the questions come from above it. */
	private int next;

	void startColumn(@Nullable CarvingMask mask, int x, int z) {
		if (mask != this.mask) {
			this.mask = mask;
			this.bits = mask == null ? new long[0] : mask.mask.toLongArray();
		}

		this.next = NONE;
		if (mask != null) {
			this.first = mask.getIndexXz(x, z);
			this.minY = mask.minY();
			this.maxY = mask.maxY();
			this.next = this.find(this.maxY);
		}
	}

	boolean isCarved(int y) {
		return this.nextBelow(y) == y;
	}

	/** The highest carved block at this height or below it. */
	int nextBelow(int y) {
		if (this.next > y) {
			this.next = this.find(y);
		}

		return this.next;
	}

	private int find(int y) {
		if (y < this.minY) {
			return NONE;
		}

		int bit = this.first + y - this.minY;
		int word = bit >> 6;
		// The array ends after the last carved block.
		long left = word < this.bits.length ? this.bits[word] & -1L >>> 63 - (bit & 63) : 0L;
		while (left == 0L) {
			if (word << 6 <= this.first) {
				return NONE;
			}

			word--;
			left = word < this.bits.length ? this.bits[word] : 0L;
		}

		int found = (word << 6) + 63 - Long.numberOfLeadingZeros(left);
		return found < this.first ? NONE : found - this.first + this.minY;
	}
}
