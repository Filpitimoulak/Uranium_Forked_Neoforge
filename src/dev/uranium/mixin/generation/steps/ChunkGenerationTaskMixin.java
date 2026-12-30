package dev.uranium.mixin.generation.steps;

import dev.uranium.generation.StepsDone;
import net.minecraft.server.level.ChunkGenerationTask;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Each new chunk goes over more than 1000 places for its steps, and nearly always finds that a chunk before it has done them. The game goes through four objects of
 * each to see that, and writes to one of them, which takes it away from the other processor cores.
 */
@Mixin(ChunkGenerationTask.class)
abstract class ChunkGenerationTaskMixin {
   @Inject(method = "scheduleChunkInLayer", at = @At("HEAD"), cancellable = true)
   private void uranium$isDone(ChunkStatus status, boolean needsGeneration, GenerationChunkHolder chunk, CallbackInfoReturnable<Boolean> cir) {
      if (needsGeneration && ((StepsDone)chunk).uranium$isDone(status)) {
         cir.setReturnValue(true);
      }
   }
}
