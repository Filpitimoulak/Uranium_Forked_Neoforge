package dev.uranium.mixin.generation.fixed_trees;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.uranium.generation.trees.FixedTrees;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkLevel.class)
abstract class ChunkLevelMixin {
   /** Who asks for a chunk with plants needs those around it that come first, too. */
   @ModifyReturnValue(method = "byStatus(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)I", at = @At("RETURN"))
   private static int uranium$andThoseBefore(int level, ChunkStatus status) {
      return FixedTrees.isActive() && status == ChunkStatus.FEATURES ? level - FixedTrees.REACH : level;
   }
}
