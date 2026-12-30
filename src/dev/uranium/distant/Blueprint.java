package dev.uranium.distant;

import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One whole building as the game puts it into the world: every block that differs from the bare ground, at its own height. It is worked out once, on the
 * exact ground, and every piece of distant land that it reaches copies its part from here.
 */
final class Blueprint {
   static final Blueprint EMPTY = new Blueprint(0, 0, 0, 0, new int[0][], new BlockState[0], 0L);
   private static final int KINDS = 4096;
   private final int chunkX;
   private final int chunkZ;
   private final int wideX;
   private final int wideZ;
   /** For each chunk, one number for each block: 4 bits x, 4 bits z, 12 how high above LandQuads.LOWEST, 12 which block. Sorted, so each column goes up. */
   private final int[][] chunks;
   private final BlockState[] kinds;
   /** How long it took, for reports. */
   final long nanos;

   private Blueprint(int chunkX, int chunkZ, int wideX, int wideZ, int[][] chunks, BlockState[] kinds, long nanos) {
      this.chunkX = chunkX;
      this.chunkZ = chunkZ;
      this.wideX = wideX;
      this.wideZ = wideZ;
      this.chunks = chunks;
      this.kinds = kinds;
      this.nanos = nanos;
   }

   static Blueprint of(Long2ObjectOpenHashMap<BlockState> blocks, long start) {
      int minX = Integer.MAX_VALUE;
      int minZ = Integer.MAX_VALUE;
      int maxX = Integer.MIN_VALUE;
      int maxZ = Integer.MIN_VALUE;

      for (long place : blocks.keySet()) {
         minX = Math.min(minX, BlockPos.getX(place) >> 4);
         minZ = Math.min(minZ, BlockPos.getZ(place) >> 4);
         maxX = Math.max(maxX, BlockPos.getX(place) >> 4);
         maxZ = Math.max(maxZ, BlockPos.getZ(place) >> 4);
      }

      if (blocks.isEmpty()) {
         return EMPTY;
      }

      int wideX = maxX - minX + 1;
      int wideZ = maxZ - minZ + 1;
      int[] counts = new int[wideX * wideZ];

      for (long place : blocks.keySet()) {
         counts[((BlockPos.getX(place) >> 4) - minX) * wideZ + (BlockPos.getZ(place) >> 4) - minZ]++;
      }

      int[][] chunks = new int[counts.length][];

      for (int i = 0; i < counts.length; i++) {
         chunks[i] = counts[i] == 0 ? IntArrays.EMPTY_ARRAY : new int[counts[i]];
      }

      Reference2IntOpenHashMap<BlockState> numbers = new Reference2IntOpenHashMap<>();
      numbers.defaultReturnValue(-1);
      List<BlockState> kinds = new ArrayList<>();

      for (var entry : blocks.long2ObjectEntrySet()) {
         long place = entry.getLongKey();
         int kind = numbers.getInt(entry.getValue());
         if (kind < 0) {
            kind = Math.min(kinds.size(), KINDS - 1);
            numbers.put(entry.getValue(), kind);
            if (kind == kinds.size()) {
               kinds.add(entry.getValue());
            }
         }

         int x = BlockPos.getX(place);
         int z = BlockPos.getZ(place);
         int chunk = ((x >> 4) - minX) * wideZ + (z >> 4) - minZ;
         chunks[chunk][--counts[chunk]] = (x & 15) << 28 | (z & 15) << 24 | BlockPos.getY(place) - LandQuads.LOWEST << 12 | kind;
      }

      for (int[] chunk : chunks) {
         // The column comes first. Which one is the first doesn't matter, only that its blocks stay together and go up.
         IntArrays.unstableSort(chunk);
      }

      return new Blueprint(minX, minZ, wideX, wideZ, chunks, kinds.toArray(BlockState[]::new), System.nanoTime() - start);
   }

   /** All blocks with a column in this square, both ends included. */
   void each(int minX, int minZ, int maxX, int maxZ, Blueprint.Visitor visitor) {
      for (int x = Math.max(minX >> 4, this.chunkX); x <= Math.min(maxX >> 4, this.chunkX + this.wideX - 1); x++) {
         for (int z = Math.max(minZ >> 4, this.chunkZ); z <= Math.min(maxZ >> 4, this.chunkZ + this.wideZ - 1); z++) {
            for (int cell : this.chunks[(x - this.chunkX) * this.wideZ + z - this.chunkZ]) {
               int blockX = (x << 4) + (cell >>> 28);
               int blockZ = (z << 4) + (cell >>> 24 & 15);
               if (blockX >= minX && blockX <= maxX && blockZ >= minZ && blockZ <= maxZ) {
                  visitor.block(blockX, (cell >>> 12 & 4095) + LandQuads.LOWEST, blockZ, this.kinds[cell & KINDS - 1]);
               }
            }
         }
      }
   }


   int blocks() {
      int count = 0;

      for (int[] chunk : this.chunks) {
         count += chunk.length;
      }

      return count;
   }

   long bytes() {
      return 100L + 4L * this.kinds.length + 20L * this.chunks.length + 4L * this.blocks();
   }

   @FunctionalInterface
   interface Visitor {
      void block(int x, int y, int z, BlockState block);
   }
}
