package dev.uranium.distant;

import java.util.Set;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Coarse columns ask for the rock in one place, and a lump of granite that is just there would become a pillar as wide as the column and as high as the wall.
 * So a column takes the rock that most of the columns around it have, unless some of them have the same as it.
 */
final class Rocks {
   private static final Set<Block> OTHERS = Set.of(
      Blocks.CALCITE, Blocks.GRAVEL, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.DRIPSTONE_BLOCK, Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE
   );

   /** So many of nine columns make a lump that is larger than a column. */
   private static final int LARGE = 3;

   private Rocks() {
   }

   /** Sand, earth, ice and the bands of the badlands are never changed. */
   static boolean isRock(BlockState block) {
      return block.is(BlockTags.BASE_STONE_OVERWORLD) || OTHERS.contains(block.getBlock());
   }

   /** The same array if there is nothing to change, as nearly everywhere. */
   static @Nullable BlockState[] most(@Nullable BlockState[] blocks) {
      boolean[] rock = null;
      BlockState last = null;
      BlockState first = null;
      boolean isRock = false;
      boolean several = false;

      for (int i = 0; i < blocks.length && !several; i++) {
         BlockState block = blocks[i];
         if (block != last && block != null) {
            last = block;
            isRock = isRock(block);
            several = isRock && first != null && block != first;
            first = isRock && first == null ? block : first;
         }
      }

      if (!several) {
         return blocks;
      }

      rock = new boolean[blocks.length];
      last = null;

      for (int i = 0; i < blocks.length; i++) {
         BlockState block = blocks[i];
         if (block != last) {
            last = block;
            isRock = block != null && isRock(block);
         }

         rock[i] = isRock;
      }

      BlockState[] result = blocks.clone();
      BlockState[] kinds = new BlockState[9];
      int[] counts = new int[9];

      for (int x = 0; x < 32; x++) {
         for (int z = 0; z < 32; z++) {
            int i = LandTile.index(x, z);
            if (rock[i]) {
               kinds[0] = blocks[i];
               counts[0] = 0;
               int size = 1;

               for (int near = i - 34; near <= i + 34; near += 34) {
                  for (int at = near - 1; at <= near + 1; at++) {
                     if (rock[at]) {
                        int kind = 0;

                        while (kind < size && kinds[kind] != blocks[at]) {
                           kind++;
                        }

                        if (kind == size) {
                           kinds[size] = blocks[at];
                           counts[size++] = 0;
                        }

                        counts[kind]++;
                     }
                  }
               }

               int most = 0;

               for (int kind = 1; kind < size; kind++) {
                  most = counts[kind] > counts[most] ? kind : most;
               }

               // Itself and two more around it: larger than a column.
               result[i] = counts[0] >= LARGE ? kinds[0] : kinds[most];
            }
         }
      }

      return result;
   }
}
