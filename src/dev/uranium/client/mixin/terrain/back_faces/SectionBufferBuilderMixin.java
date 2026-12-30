package dev.uranium.client.mixin.terrain.back_faces;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import dev.uranium.client.terrain.FaceGroups;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(SectionBufferBuilder.class)
abstract class SectionBufferBuilderMixin {
	@Shadow
	@Final
	private ByteBufferBuilder buffer;

	@Shadow
	@Final
	private ChunkSectionLayer layer;

	@Shadow
	private int vertices;

	/**
	 * By now the model faces are in the buffer too, also the ones that Fabric API's renderer keeps for itself until the end.
	 * See-through faces keep their order: they are sorted by distance.
	 */
	@WrapMethod(method = "storeMesh")
	private @Nullable MeshData uranium$sortFaces(Operation<MeshData> original) {
		int[] groups = this.layer.translucent() ? null
				: FaceGroups.sort(this.buffer, this.vertices / 4, this.layer.vertexBufferFaceSize(), this.layer.vertexBufferBakedFaceSize());
		MeshData mesh = original.call();
		if (mesh != null) {
			((FaceGroups.OfMesh) mesh).uranium$setGroups(groups);
		}

		return mesh;
	}
}
