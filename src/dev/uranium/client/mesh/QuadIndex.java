package dev.uranium.client.mesh;

import org.jspecify.annotations.Nullable;

/**
 * Remembers the number given to each quad object seen while building a section.
 *
 * <p>Vanilla numbers quads by value, which hashes about 25 numbers for every face placed. Nearly all faces come from the
 * same few model objects, so checking for the same object first answers almost every lookup. A miss still asks vanilla.
 */
public final class QuadIndex {
	private @Nullable Object[] keys = new Object[256];
	private int[] values = new int[256];
	private int size;

	public int get(Object quad) {
		Object[] keys = this.keys;
		int mask = keys.length - 1;
		for (int slot = slot(quad, mask); ; slot = slot + 1 & mask) {
			Object key = keys[slot];
			if (key == quad) {
				return this.values[slot];
			}

			if (key == null) {
				return -1;
			}
		}
	}

	public void put(Object quad, int value) {
		if (this.size * 2 >= this.keys.length) {
			this.grow();
		}

		this.insert(quad, value);
		this.size++;
	}

	private void insert(Object quad, int value) {
		int mask = this.keys.length - 1;
		int slot = slot(quad, mask);
		while (this.keys[slot] != null) {
			slot = slot + 1 & mask;
		}

		this.keys[slot] = quad;
		this.values[slot] = value;
	}

	private void grow() {
		Object[] oldKeys = this.keys;
		int[] oldValues = this.values;
		this.keys = new Object[oldKeys.length * 2];
		this.values = new int[oldKeys.length * 2];
		for (int i = 0; i < oldKeys.length; i++) {
			if (oldKeys[i] != null) {
				this.insert(oldKeys[i], oldValues[i]);
			}
		}
	}

	private static int slot(Object quad, int mask) {
		int hash = System.identityHashCode(quad);
		return (hash ^ hash >>> 15) & mask;
	}
}
