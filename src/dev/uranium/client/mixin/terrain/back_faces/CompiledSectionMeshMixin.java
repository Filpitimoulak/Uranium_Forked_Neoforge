package dev.uranium.client.mixin.terrain.back_faces;

import dev.uranium.client.terrain.FaceGroups;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.TranslucencyPointOfView;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CompiledSectionMesh.class)
abstract class CompiledSectionMeshMixin implements FaceGroups.OfSection {
	@Unique
	private int[] @Nullable [] uranium$groups;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void uranium$keepGroups(TranslucencyPointOfView view, SectionCompiler.Results results, long startTime, CallbackInfo ci) {
		results.renderedLayers.forEach((layer, mesh) -> {
			int[] groups = ((FaceGroups.OfMesh) mesh).uranium$groups();
			if (groups != null) {
				if (this.uranium$groups == null) {
					this.uranium$groups = new int[ChunkSectionLayer.values().length][];
				}

				this.uranium$groups[layer.ordinal()] = groups;
			}
		});
	}

	@Override
	public int @Nullable [] uranium$groups(ChunkSectionLayer layer) {
		return this.uranium$groups == null ? null : this.uranium$groups[layer.ordinal()];
	}
}
