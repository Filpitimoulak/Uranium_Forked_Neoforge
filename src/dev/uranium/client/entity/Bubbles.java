package dev.uranium.client.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

public final class Bubbles {
   private Bubbles() {
   }

   /** Whether no block that this box touches is a column of bubbles. The same blocks as Level.getBlockStatesIfLoaded, which has none where a chunk is missing. */
   public static boolean areNone(Level level, AABB box) {
      int x0 = Mth.floor(box.minX);
      int y0 = Mth.floor(box.minY);
      int z0 = Mth.floor(box.minZ);
      int x1 = Mth.floor(box.maxX);
      int y1 = Mth.floor(box.maxY);
      int z1 = Mth.floor(box.maxZ);
      if (!level.hasChunksAt(x0, y0, z0, x1, y1, z1)) {
         return true;
      }

      BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

      for (int y = y0; y <= y1; y++) {
         for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
               if (level.getBlockState(at.set(x, y, z)).is(Blocks.BUBBLE_COLUMN)) {
                  return false;
               }
            }
         }
      }

      return true;
   }
}
