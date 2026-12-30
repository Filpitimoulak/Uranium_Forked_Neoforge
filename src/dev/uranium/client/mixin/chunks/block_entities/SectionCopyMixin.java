package dev.uranium.client.mixin.chunks.block_entities;

import com.google.common.collect.ImmutableMap;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Map;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A copy of one section is only ever asked about block entities inside it, so the rest of the chunk's are left out. */
@Mixin(SectionCopy.class)
abstract class SectionCopyMixin {
	@WrapOperation(
			method = "<init>",
			at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableMap;copyOf(Ljava/util/Map;)Lcom/google/common/collect/ImmutableMap;")
	)
	private ImmutableMap<BlockPos, BlockEntity> uranium$copyOnlyThisSection(Map<BlockPos, BlockEntity> all,
			Operation<ImmutableMap<BlockPos, BlockEntity>> original, @Local(argsOnly = true) LevelChunk chunk, @Local(argsOnly = true) int sectionIndex) {
		if (all.isEmpty()) {
			return ImmutableMap.of();
		}

		int sectionY = chunk.getSectionYFromSectionIndex(sectionIndex);
		ImmutableMap.Builder<BlockPos, BlockEntity> builder = null;
		for (Map.Entry<BlockPos, BlockEntity> entry : all.entrySet()) {
			if (SectionPos.blockToSectionCoord(entry.getKey().getY()) == sectionY) {
				if (builder == null) {
					builder = ImmutableMap.builder();
				}

				builder.put(entry);
			}
		}

		return builder == null ? ImmutableMap.of() : builder.build();
	}
}
