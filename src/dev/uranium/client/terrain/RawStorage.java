package dev.uranium.client.terrain;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;

/** Added to vanilla's per-frame GPU storage so blocks that are already laid out can be copied in one go. */
public interface RawStorage {
	int uranium$blockSize();

	/** Copies {@code count} blocks from native memory and returns where they went. */
	GpuBufferSlice uranium$write(long address, int count);
}
