package dev.uranium.mixin.generation.fixed_trees;

import dev.uranium.generation.trees.WaitingBlocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ProtoChunk.class)
abstract class ProtoChunkMixin implements WaitingBlocks.Holder {
   @Unique
   private @Nullable WaitingBlocks uranium$waiting;

   @Override
   public @Nullable WaitingBlocks uranium$waiting() {
      return this.uranium$waiting;
   }

   @Override
   public void uranium$setWaiting(@Nullable WaitingBlocks waiting) {
      this.uranium$waiting = waiting;
   }
}
