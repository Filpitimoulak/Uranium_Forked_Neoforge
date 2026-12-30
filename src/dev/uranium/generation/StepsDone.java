package dev.uranium.generation;

import net.minecraft.world.level.chunk.status.ChunkStatus;

/** A chunk in the making that keeps the last step it has finished in one number. */
public interface StepsDone {
   /** True only if the game's own way would find the step finished, too. */
   boolean uranium$isDone(ChunkStatus status);
}
