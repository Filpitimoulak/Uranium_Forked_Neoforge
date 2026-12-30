package dev.uranium.client.terrain;

/** A buffer of the graphics card that remembers the views shaders read it through. They live exactly as long as the buffer. */
public interface BufferViews {
	/** Buffers that are read in ever new places would collect views without end, so any more than this are made as before. */
	int MOST = 16;

	/** The remembered view, or 0. */
	long uranium$view(long offset, long length, int format);

	/** Returns whether the buffer keeps the view from now on, and destroys it itself. */
	boolean uranium$keepView(long offset, long length, int format, long view);
}
