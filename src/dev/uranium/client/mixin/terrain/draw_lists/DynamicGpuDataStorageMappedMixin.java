package dev.uranium.client.mixin.terrain.draw_lists;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.uranium.client.terrain.RawStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(DynamicGpuDataStorageMapped.class)
abstract class DynamicGpuDataStorageMappedMixin implements RawStorage {
	@Shadow
	@Final
	private int blockSize;

	@Shadow
	private MappableRingBuffer ringBuffer;

	@Shadow
	private int nextBlock;

	@Shadow
	private int capacity;

	@Shadow
	private DynamicGpuDataStorage.@Nullable DynamicGpuData lastData;

	@Shadow
	private void resizeBuffers(int newCapacity) {
	}

	@Override
	public int uranium$blockSize() {
		return this.blockSize;
	}

	@Override
	public GpuBufferSlice uranium$write(long address, int count) {
		if (this.nextBlock + count > this.capacity) {
			this.resizeBuffers(Mth.smallestEncompassingPowerOfTwo(Math.max(this.capacity + 1, count)));
		}

		long length = (long) count * this.blockSize;
		GpuBufferSlice slice = this.ringBuffer.currentBuffer().slice((long) this.nextBlock * this.blockSize, length);
		try (GpuBufferSlice.MappedView view = slice.map(false, true)) {
			MemoryUtil.memCopy(address, MemoryUtil.memAddress(view.data()), length);
		}

		this.nextBlock += count;
		this.lastData = null;
		return slice;
	}
}
