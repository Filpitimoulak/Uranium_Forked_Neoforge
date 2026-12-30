package dev.uranium.client.mixin.terrain.back_faces;

import com.mojang.blaze3d.vertex.MeshData;
import dev.uranium.client.terrain.FaceGroups;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(MeshData.class)
abstract class MeshDataMixin implements FaceGroups.OfMesh {
	@Unique
	private int @Nullable [] uranium$groups;

	@Override
	public int @Nullable [] uranium$groups() {
		return this.uranium$groups;
	}

	@Override
	public void uranium$setGroups(int @Nullable [] starts) {
		this.uranium$groups = starts;
	}
}
