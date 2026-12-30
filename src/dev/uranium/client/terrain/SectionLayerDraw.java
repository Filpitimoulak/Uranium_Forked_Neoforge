package dev.uranium.client.terrain;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.IndexType;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.jspecify.annotations.Nullable;

/** Everything needed to draw one layer of one chunk section. Only changes when the section is uploaded again. */
public record SectionLayerDraw(
		ChunkSectionLayer layer,
		GpuBuffer vertexBuffer,
		@Nullable GpuBuffer indexBuffer,
		@Nullable IndexType indexType,
		int indexCount,
		int firstIndex,
		int vertexStart,
		int bakedFaceStart,
		int @Nullable [] faceGroups
) {
}
