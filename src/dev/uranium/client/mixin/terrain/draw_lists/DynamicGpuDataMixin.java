package dev.uranium.client.mixin.terrain.draw_lists;

import dev.uranium.client.terrain.DynamicGpuDataStorages;
import dev.uranium.client.terrain.RawStorage;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.DynamicGpuDataStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(DynamicGpuData.class)
abstract class DynamicGpuDataMixin implements DynamicGpuDataStorages {
	@Shadow
	private @Nullable DynamicGpuDataStorage<DynamicGpuData.ChunkSectionInfo> chunkSections;

	@Shadow
	private @Nullable DynamicGpuDataStorageMapped<DynamicGpuData.IndexedDraw> chunkSectionsCommandBuffer;

	@Override
	public RawStorage uranium$sectionStorage() {
		return (RawStorage) this.chunkSections;
	}

	@Override
	public RawStorage uranium$commandStorage() {
		return (RawStorage) this.chunkSectionsCommandBuffer;
	}
}
