package dev.uranium.client.mixin.terrain.draw_lists;

import dev.uranium.client.terrain.SectionDrawCache;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(CompiledSectionMesh.class)
abstract class CompiledSectionMeshMixin implements SectionDrawCache {
	@Unique
	private volatile int @Nullable [] uranium$record;

	@Unique
	private volatile @Nullable Object uranium$section;

	@Override
	public int @Nullable [] uranium$record() {
		return this.uranium$record;
	}

	@Override
	public void uranium$setRecord(int @Nullable [] record) {
		this.uranium$record = record;
	}

	@Override
	public @Nullable Object uranium$section() {
		return this.uranium$section;
	}

	@Override
	public void uranium$setSection(Object section) {
		this.uranium$section = section;
	}
}
