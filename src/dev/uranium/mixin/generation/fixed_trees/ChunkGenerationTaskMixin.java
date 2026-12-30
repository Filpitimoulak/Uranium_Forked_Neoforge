package dev.uranium.mixin.generation.fixed_trees;

import dev.uranium.generation.trees.FixedTrees;
import net.minecraft.server.level.ChunkGenerationTask;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Each turn of the plants is a step of its own: the next one starts when all chunks of the one before are done. */
@Mixin(ChunkGenerationTask.class)
abstract class ChunkGenerationTaskMixin {
   @Shadow
   @Final
   private ChunkPos pos;
   @Shadow
   @Final
   public ChunkStatus targetStatus;
   @Shadow
   private @Nullable ChunkStatus scheduledStatus;
   @Shadow
   private volatile boolean markedForCancellation;
   @Shadow
   @Final
   private StaticCache2D<GenerationChunkHolder> cache;
   @Shadow
   private boolean needsGeneration;
   @Unique
   private int uranium$turn;
   @Shadow
   private boolean scheduleChunkInLayer(ChunkStatus status, boolean needsGeneration, GenerationChunkHolder chunkHolder) {
      throw new AssertionError();
   }

   @Unique
   private boolean uranium$isOrdered() {
      return FixedTrees.isActive() && this.needsGeneration && !this.targetStatus.isBefore(ChunkStatus.FEATURES);
   }

   @Unique
   private FixedTrees.Way uranium$way() {
      return FixedTrees.Way.of(this.pos.x(), this.pos.z(), this.targetStatus.isBefore(ChunkStatus.LIGHT) ? 0 : 1);
   }

   @Inject(method = "scheduleNextLayer", at = @At("HEAD"), cancellable = true)
   private void uranium$inTurns(CallbackInfo ci) {
      if (this.scheduledStatus == ChunkStatus.TERRAIN && this.uranium$isOrdered()) {
         this.uranium$schedule(ChunkStatus.FEATURES, this.uranium$way().turn(this.uranium$turn));
         if (++this.uranium$turn == FixedTrees.TURNS) {
            this.scheduledStatus = ChunkStatus.FEATURES;
         }

         ci.cancel();
      }
   }

   /** Not all of the square around a chunk has to come first, so not all of it gets ground either. */
   @Inject(method = "scheduleLayer", at = @At("HEAD"), cancellable = true)
   private void uranium$onlyNeeded(ChunkStatus status, boolean needsGeneration, CallbackInfo ci) {
      if (needsGeneration && status.isBefore(ChunkStatus.FEATURES) && this.uranium$isOrdered()) {
         this.uranium$schedule(status, this.uranium$way().step(status));
         ci.cancel();
      }
   }

   @Unique
   private void uranium$schedule(ChunkStatus status, int[] chunks) {
      for (int place : chunks) {
         if (this.markedForCancellation
            || !this.scheduleChunkInLayer(status, true, this.cache.get(this.pos.x() + (place >> 16), this.pos.z() + (short)place))) {
            return;
         }
      }
   }
}
