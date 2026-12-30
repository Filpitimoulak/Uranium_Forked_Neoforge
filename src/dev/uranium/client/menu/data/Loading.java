package dev.uranium.client.menu.data;

import dev.uranium.client.menu.motion.Motion;

/** How far something has come, moving smoothly towards where it really is. It never holds anything up: when it is done, it is done. */
public final class Loading {
	/** How quickly the part that is missing shrinks, per second. */
	private static final double SPEED = 9;

	private double real;
	private double shown;

	/** @param fraction from 0 to 1. It never goes back, because the game sometimes starts counting again. */
	public void reach(double fraction) {
		this.real = Math.max(this.real, Motion.clamp01(fraction));
	}

	public void advance(double seconds, boolean motion) {
		this.shown = motion && this.real < 1 ? this.real + (this.shown - this.real) * Math.exp(-SPEED * seconds) : this.real;
	}

	public double shown() {
		return this.shown;
	}

	public boolean isDone() {
		return this.real >= 1;
	}
}
