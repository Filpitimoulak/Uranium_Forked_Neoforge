package dev.uranium.client.particle;

import dev.uranium.client.thread.Helpers;
import org.jspecify.annotations.Nullable;

/**
 * Light already looked up while collecting this frame's particles. Clouds of particles sit in the same few blocks, and light
 * cannot change in the middle of a frame.
 */
public final class ParticleLight {
	public static final int UNKNOWN = Integer.MIN_VALUE;
	private static final int SIZE = 4096;
	/** One for each thread that collects particles. */
	private static final @Nullable ParticleLight[] CACHES = new ParticleLight[Helpers.WORKERS];
	private static int frame;
	private static boolean collecting;

	private final long[] keys = new long[SIZE];
	private final int[] values = new int[SIZE];
	/** The frame each slot was filled in, so starting a frame does not have to clear anything. */
	private final int[] frames = new int[SIZE];

	private ParticleLight() {
	}

	public static void begin() {
		frame++;
		collecting = true;
	}

	public static void end() {
		collecting = false;
	}

	/** The calling thread's cache, or null when it is not collecting particles. */
	public static @Nullable ParticleLight active() {
		int worker = collecting ? Helpers.number() : -1;
		if (worker < 0) {
			return null;
		}

		ParticleLight cache = CACHES[worker];
		return cache != null ? cache : (CACHES[worker] = new ParticleLight());
	}

	private static int slot(long key) {
		return (int) (key * 0x9E3779B97F4A7C15L >>> 52);
	}

	public int get(long key) {
		int slot = slot(key);
		return this.frames[slot] == frame && this.keys[slot] == key ? this.values[slot] : UNKNOWN;
	}

	public void put(long key, int value) {
		int slot = slot(key);
		this.keys[slot] = key;
		this.values[slot] = value;
		this.frames[slot] = frame;
	}
}
