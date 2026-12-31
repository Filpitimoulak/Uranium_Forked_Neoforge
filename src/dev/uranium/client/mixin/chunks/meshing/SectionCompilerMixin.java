package dev.uranium.client.mixin.chunks.meshing;

import dev.uranium.loader.Loader;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.uranium.client.mesh.MeshSnapshot;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.core.BlockPos;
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
	private BlockStateModelSet blockModelSet;

	@WrapOperation(
			method = Loader.SECTION_COMPILE,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;betweenClosed(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Ljava/lang/Iterable;")
	)
	private Iterable<BlockPos> uranium$visitOnlyWhatShows(BlockPos min, BlockPos max, Operation<Iterable<BlockPos>> original,
			@Local(argsOnly = true) RenderSectionRegion region, @Local VisGraph visGraph) {
		return MeshSnapshot.begin(region, min, this.blockModelSet, visGraph, (Object) this instanceof MeshSnapshot.SkipsBuriedBlocks);
	}

	@Inject(method = Loader.SECTION_COMPILE, at = @At("RETURN"))
	private void uranium$endSnapshot(CallbackInfoReturnable<SectionCompiler.Results> cir, @Local(argsOnly = true) RenderSectionRegion region) {
		MeshSnapshot.end(region);
	}
}
