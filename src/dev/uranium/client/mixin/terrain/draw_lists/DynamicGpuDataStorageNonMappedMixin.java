package dev.uranium.client.mixin.terrain.draw_lists;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.uranium.client.terrain.RawStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorageNonMapped;
import net.minecraft.util.Mth;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(DynamicGpuDataStorageNonMapped.class)
abstract class DynamicGpuDataStorageNonMappedMixin implements RawStorage {
	@Shadow
	@Final
	private int blockSize;

	@Shadow
	private GpuBuffer gpuBuffer;

	@Shadow
	private int nextBlock;

	@Shadow
	private int capacity;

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

		int length = count * this.blockSize;
		GpuBufferSlice slice = this.gpuBuffer.slice((long) this.nextBlock * this.blockSize, length);
		RenderSystem.getDevice().createCommandEncoder().writeToBuffer(slice, MemoryUtil.memByteBuffer(address, length));
		this.nextBlock += count;
		return slice;
	}
}
