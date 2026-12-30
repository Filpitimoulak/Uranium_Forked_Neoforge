package dev.uranium.distant;

import java.util.TreeMap;

/** Hands out runs of pages in one large buffer and takes them back. Neighbouring free runs grow together again. */
public final class Pages {
	/** From the first page of each free run to how long it is. */
	private final TreeMap<Integer, Integer> free = new TreeMap<>();
	private int size;
	private int used;

	public Pages(int size) {
		this.size = size;
		this.free.put(0, size);
	}

	/** @return the first page, or -1 if there is no run that long */
	public int take(int count) {
		for (var run : this.free.entrySet()) {
			int length = run.getValue();
			if (length >= count) {
				int first = run.getKey();
				this.free.remove(first);
				if (length > count) {
					this.free.put(first + count, length - count);
				}

				this.used += count;
				return first;
			}
		}

		return -1;
	}

	public void give(int first, int count) {
		this.used -= count;
		var before = this.free.lowerEntry(first);
		if (before != null && before.getKey() + before.getValue() == first) {
			first = before.getKey();
			count += before.getValue();
		}

		Integer after = this.free.remove(first + count);
		if (after != null) {
			count += after;
		}

		this.free.put(first, count);
	}

	/** Adds pages at the end. */
	public void grow(int size) {
		int more = size - this.size;
		int end = this.size;
		this.size = size;
		this.used += more;
		this.give(end, more);
	}

	public int size() {
		return this.size;
	}

	public int used() {
		return this.used;
	}
}
