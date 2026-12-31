package dev.uranium.client.mixin.chunks.fabric_blocks;

import dev.uranium.loader.Loader;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.uranium.client.mesh.MeshSnapshot;
import dev.uranium.client.mesh.SnapshotRegion;
import java.util.Map;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SectionCompiler.class)
abstract class SectionCompilerMixin {
	@Shadow
	@Final
	private boolean ambientOcclusion;

	@Shadow
	@Final
	private BlockColors blockColors;

	@Shadow
	private SectionBufferBuilder getOrBeginLayer(Map<ChunkSectionLayer, SectionBufferBuilder> startedLayers, SectionBufferBuilderPack buffers, ChunkSectionLayer layer) {
		throw new AssertionError();
	}

	@Inject(
			method = Loader.SECTION_COMPILE,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;betweenClosed(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Ljava/lang/Iterable;", shift = At.Shift.AFTER)
	)
	private void uranium$beginSection(CallbackInfoReturnable<SectionCompiler.Results> cir, @Local(argsOnly = true) RenderSectionRegion region,
			@Local(argsOnly = true) SectionBufferBuilderPack builders, @Local Map<ChunkSectionLayer, SectionBufferBuilder> startedLayers) {
		MeshSnapshot snapshot = region instanceof SnapshotRegion holder ? holder.uranium$snapshot() : null;
		if (snapshot != null) {
			snapshot.fabricBlocks().begin(this.ambientOcclusion, this.blockColors, layer -> this.getOrBeginLayer(startedLayers, builders, layer));
		}
	}
}
