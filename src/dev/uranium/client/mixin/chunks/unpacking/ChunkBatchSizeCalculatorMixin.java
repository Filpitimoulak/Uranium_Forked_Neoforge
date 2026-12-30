package dev.uranium.client.mixin.chunks.unpacking;

import dev.uranium.client.chunk.UnpackedChunk;
import net.minecraft.client.multiplayer.ChunkBatchSizeCalculator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ChunkBatchSizeCalculator.class)
abstract class ChunkBatchSizeCalculatorMixin implements UnpackedChunk.BatchTime {
   @Shadow
   private volatile long chunkBatchStartTime;

   @Override
   public void uranium$leaveOut(long nanos) {
      this.chunkBatchStartTime += nanos;
   }
}
