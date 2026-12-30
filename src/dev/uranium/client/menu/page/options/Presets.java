package dev.uranium.client.menu.page.options;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * Values for several settings at once. Nothing saves which preset was chosen: one is in use as long as all its values are. Values that fit none are Custom.
 * As long as this object is there, going around comes back to them.
 */
final class Presets {
	static final int CUSTOM = -1;
	private final List<Part<?>> parts;
	private final int count;
	/** Puts back what the player had when Custom was left, null if it never was. */
	private @Nullable List<Runnable> mix;

	Presets(List<Part<?>> parts, int count) {
		this.parts = parts;
		this.count = count;
	}

	/** One setting, with its value in each of the presets; null where the preset leaves it as it is. */
	record Part<T>(Supplier<T> now, Consumer<T> change, List<@Nullable T> values) {
		private boolean matches(int preset) {
			T value = this.values.get(preset);
			return value == null || value.equals(this.now.get());
		}

		private void apply(int preset) {
			if (!this.matches(preset)) {
				this.change.accept(this.values.get(preset));
			}
		}

		private Runnable keep() {
			T kept = this.now.get();
			return () -> {
				if (!kept.equals(this.now.get())) {
					this.change.accept(kept);
				}
			};
		}
	}

	int count() {
		return this.count;
	}

	/** The first one whose values are all set, or {@link #CUSTOM}. */
	int current() {
		for (int preset = 0; preset < this.count; preset++) {
			int wanted = preset;
			if (this.parts.stream().allMatch(part -> part.matches(wanted))) {
				return preset;
			}
		}

		return CUSTOM;
	}

	/** Whether there is a mix of the player's own, in use or to come back to. */
	boolean hasMix() {
		return this.mix != null || this.current() == CUSTOM;
	}

	/** Custom puts the player's own mix back, and does nothing without one. */
	void choose(int preset) {
		if (this.current() == CUSTOM) {
			this.mix = this.parts.stream().map(Part::keep).toList();
		}

		if (preset != CUSTOM) {
			this.parts.forEach(part -> part.apply(preset));
		} else if (this.mix != null) {
			this.mix.forEach(Runnable::run);
		}
	}

	/** After the last one comes the first. Custom lies between them, but only for somebody who had a mix of their own. */
	void step(int direction) {
		int now = this.current();
		int next = Math.floorMod((now == CUSTOM ? this.count : now) + direction, this.hasMix() ? this.count + 1 : this.count);
		this.choose(next == this.count ? CUSTOM : next);
	}
}
