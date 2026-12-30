package dev.uranium.mixin.generation.steps;

import dev.uranium.generation.StepsDone;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GenerationChunkHolder.class)
abstract class GenerationChunkHolderMixin implements StepsDone {
   @Shadow
   private volatile @Nullable ChunkStatus highestAllowedStatus;
   /** The last finished step and one more. A step that is finished stays so as long as this object lives, only those that aren't can be taken back. */
   @Unique
   private volatile int uranium$done;

   /** One chunk finishes its steps one after the other. */
   @Inject(method = "completeFuture", at = @At("RETURN"))
   private void uranium$oneMore(ChunkStatus status, ChunkAccess chunk, CallbackInfo ci) {
      this.uranium$done = Math.max(this.uranium$done, status.getIndex() + 1);
   }

   @Override
   public boolean uranium$isDone(ChunkStatus status) {
      if (this.uranium$done <= status.getIndex()) {
         return false;
      }

      ChunkStatus allowed = this.highestAllowedStatus;
      return allowed != null && !status.isAfter(allowed);
   }
}
