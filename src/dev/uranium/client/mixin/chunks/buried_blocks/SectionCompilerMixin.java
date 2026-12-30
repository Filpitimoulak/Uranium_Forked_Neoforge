package dev.uranium.client.mixin.chunks.buried_blocks;

import dev.uranium.client.mesh.MeshSnapshot;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import org.spongepowered.asm.mixin.Mixin;

/** Only a sign for {@link MeshSnapshot}, which knows the blocks around. Mods that show more faces than the game need every block. */
@StandsInFor({
		"net.minecraft.world.level.block.Block.shouldRenderFace",
		"net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase.skipRendering",
		"net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase.getFaceOcclusionShape"
})
@Mixin(SectionCompiler.class)
abstract class SectionCompilerMixin implements MeshSnapshot.SkipsBuriedBlocks {
}
