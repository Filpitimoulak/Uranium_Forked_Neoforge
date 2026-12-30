package dev.uranium.generation.trees;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The part of the world around a chunk that gets its plants. Places far from it have to be asked here, never in their chunk. */
public interface FarPlants {
   boolean uranium$isFar(int x, int z);

   /**
    * Whether this place is 2 or more chunks away while plants are made. The game lets nobody write there, but reading works, and then it depends on the way whether ground,
    * plants or nothing is there yet. So nobody looks: it is air down to the lowest block, always. Only a building that is worked through as a whole asks such things.
    */
   boolean uranium$isBeyond(int x, int z);

   BlockState uranium$far(BlockPos pos);

   void uranium$setFar(BlockPos pos, BlockState state);
}
