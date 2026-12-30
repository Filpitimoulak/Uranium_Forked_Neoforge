package dev.uranium.distant;

import java.util.Arrays;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * What lies between a footing and the highest block of its column where it isn't that block: the air inside the cage of an End pillar, the fences below a
 * lantern, the slab below a stair. Without it all of that is the highest block again. Counted down from the highest block, so that a column keeps its cells
 * when its footing changes. Only with distant.visited_shapes, only in squares of level 0.
 */
final class Middle {
   /**
    * Cells of one square in the file, at most. More is taken for a damaged list: the square keeps its columns as they are. This is one for
    * each column, 8 KB, and far more than explored land usually has.
    */
   static final int MOST = 1024;
   /** For one chunk while it is read: a quarter of a square, so that a square made of four of them never has more than MOST. */
   static final int MOST_IN_CHUNK = MOST / 4;
   /** Off: nothing is made, read or written, and the files are the same as without it. Not final, so that tests can compare both. */
   static boolean on = Shapes.VISITED;
   /** For each column, the block at depth d (1 is right below the highest block) at d - 1, null where it is the highest block. Never changed once set. */
   private final @Nullable BlockState[] @Nullable [] cells;

   Middle(int columns) {
      this.cells = new BlockState[columns][];
   }

   boolean has(int i) {
      return this.cells[i] != null;
   }

   /** The block this far below the highest one, or null where it is that block. */
   @Nullable BlockState at(int i, int depth) {
      @Nullable BlockState[] column = this.cells[i];
      return column != null && depth >= 1 && depth <= column.length ? column[depth - 1] : null;
   }

   /** How far down this column has cells of its own: the footing is one further. */
   int depth(int i) {
      return this.cells[i] == null ? 0 : this.cells[i].length;
   }

   @Nullable BlockState @Nullable [] column(int i) {
      return this.cells[i];
   }

   /** The column is kept as it is, it must not change afterwards. Null or one without any block is none. */
   void set(int i, @Nullable BlockState @Nullable [] column) {
      this.cells[i] = column != null && count(column) > 0 ? column : null;
   }

   void clear(int i) {
      this.cells[i] = null;
   }

   int count() {
      int count = 0;

      for (@Nullable BlockState[] column : this.cells) {
         count += column == null ? 0 : count(column);
      }

      return count;
   }

   private static int count(@Nullable BlockState[] column) {
      int count = 0;

      for (BlockState block : column) {
         count += block == null ? 0 : 1;
      }

      return count;
   }

   static boolean isSame(@Nullable Middle one, int i, @Nullable Middle other, int j) {
      return Arrays.equals(one == null ? null : one.cells[i], other == null ? null : other.cells[j]);
   }

   /** In the file: x and z of the column, its depth and the block's number in the square's list of blocks. Nothing above 40 bits. */
   static long entry(int x, int z, int depth, int number) {
      return (long)x << 32 | (long)z << 24 | (long)depth << 16 | number;
   }

   static int x(long entry) {
      return (int)(entry >>> 32 & 255);
   }

   static int z(long entry) {
      return (int)(entry >>> 24 & 255);
   }

   static int depth(long entry) {
      return (int)(entry >>> 16 & 255);
   }

   static int number(long entry) {
      return (int)(entry & 65535);
   }

   static boolean isEntry(long entry) {
      return entry >>> 40 == 0;
   }
}
