package dev.uranium.mixin.generation.fixed_trees;

import dev.uranium.generation.trees.FixedTrees;
import dev.uranium.generation.trees.WaitingBlocks;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkStatusTasks.class)
abstract class ChunkStatusTasksMixin {
   /** The first step that waits for the plants of all chunks around. */
   @Inject(method = "light", at = @At("HEAD"))
   private static void uranium$putWaitingBlocks(
      WorldGenContext context,
      ChunkStep step,
      StaticCache2D<GenerationChunkHolder> chunks,
      ChunkAccess chunk,
      CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cir
   ) {
      if (FixedTrees.isActive() && WaitingBlocks.isOpen(chunk)) {
         ServerLevel level = context.level();
         WaitingBlocks.finish(chunk, (pos, state, entity, inside) -> {
            BlockState old = chunk.setBlockState(pos, state, 3);
            if (old != null) {
               level.updatePOIOnBlockStateChange(pos, old, state);
               if (old.hasBlockEntity() && !state.hasBlockEntity()) {
                  chunk.removeBlockEntity(pos);
               }
            }

            if (state.hasBlockEntity() && entity != null) {
               // Itself, as the game does it: it can hold more than it saves.
               chunk.setBlockEntity(entity);
            } else if (state.hasBlockEntity() && inside != null) {
               chunk.setBlockEntityNbt(inside);
            } else if (state.hasBlockEntity()) {
               CompoundTag tag = new CompoundTag();
               tag.putInt("x", pos.getX());
               tag.putInt("y", pos.getY());
               tag.putInt("z", pos.getZ());
               tag.putString("id", "DUMMY");
               chunk.setBlockEntityNbt(tag);
            }

            if (!state.getFluidState().isEmpty()) {
               chunk.markPosForPostProcessing(pos);
            }
         });
      }
   }

   /**
    * The game doesn't note that a chunk without plants of its own has changed when one beside it plants there. If its bare ground was saved before, those
    * blocks would be missing after loading, and chunks still to come would find other land.
    */
   @Inject(method = "generateFeatures", at = @At("RETURN"))
   private static void uranium$saveAgain(
      WorldGenContext context,
      ChunkStep step,
      StaticCache2D<GenerationChunkHolder> chunks,
      ChunkAccess chunk,
      CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cir
   ) {
      if (FixedTrees.isActive()) {
         for (int i = 0; i < 9; i++) {
            ChunkAccess next = chunks.get(chunk.getPos().x() + i / 3 - 1, chunk.getPos().z() + i % 3 - 1).getChunkIfPresentUnchecked(ChunkStatus.TERRAIN);
            if (next != null) {
               next.markUnsaved();
            }
         }
      }
   }
}
