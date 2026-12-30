package dev.uranium.distant;

import java.util.Arrays;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/**
 * Which columns of coarse pieces show the chorus plants of a list. A stem is one block wide, and as a column of 4 x 4 blocks each of them would be sixteen: seen from
 * above, five times as much chorus as there is. So only so many columns have any as the real plants cover, spread evenly: every plant keeps its thickest column with
 * 2 blocks a column, and of a few plants beside each other one stays with 4. All of this only depends on the list, so every piece that shows it leaves out the same.
 */
final class Thinning {
   private final int level;
   private final int size;
   /** For each tree of the list the cells that stay, null for what isn't chorus. */
   private final int[][] kept;

   private Thinning(int level, int size, int[][] kept) {
      this.level = level;
      this.size = size;
      this.kept = kept;
   }

   /** Null if everything of this list is shown. */
   static @Nullable Thinning of(Groves.Grove grove, int level) {
      boolean[] isChorus = new boolean[grove.kinds().length];
      boolean any = false;

      for (int i = 0; i < isChorus.length; i++) {
         isChorus[i] = grove.kinds()[i].is(Blocks.CHORUS_PLANT) || grove.kinds()[i].is(Blocks.CHORUS_FLOWER);
         any |= isChorus[i];
      }

      if (level == 0 || !any) {
         return null;
      }

      int size = grove.size();
      Plant[] plants = new Plant[grove.trees()];
      int count = 0;

      for (int tree = 0; tree < grove.trees(); tree++) {
         int from = grove.starts()[tree];
         if (grove.feet()[tree] != Groves.Grove.NO_FOOT && isChorus[Groves.Grove.kind(grove.runs()[from])]) {
            plants[count++] = Plant.of(grove, tree, level);
         }
      }

      plants = Arrays.copyOf(plants, count);
      // Neighbors in this order are neighbors on the land, too.
      Arrays.sort(plants, (a, b) -> a.place != b.place ? Integer.compare(a.place, b.place) : Integer.compare(a.tree, b.tree));
      int[][] kept = new int[grove.trees()][];
      int full = 1 << 2 * level;
      int luck = grove.minX() * 739982445 ^ grove.minZ() * 695872825;
      luck = (luck ^ luck >>> 15) * 1531715373;
      int owed = ((luck ^ luck >>> 13) & full - 1) - full / 2;
      Plant best = null;

      for (Plant plant : plants) {
         kept[plant.tree] = new int[0];
         owed += plant.area;
         if (level == 1) {
            int cells = Math.clamp(Math.floorDiv(owed + full / 2, full), 1, plant.cells.length);
            kept[plant.tree] = Arrays.copyOf(plant.cells, cells);
            owed = Math.max(owed - cells * full, -full);
         } else {
            best = best == null || plant.blocks > best.blocks ? plant : best;
            if (owed >= full / 2) {
               kept[best.tree] = Arrays.copyOf(best.cells, 1);
               owed -= full;
               best = null;
            }
         }
      }

      return new Thinning(level, size, kept);
   }

   boolean leavesOut(int tree, int column) {
      int[] cells = this.kept[tree];
      if (cells == null) {
         return false;
      }

      int cell = cell(column, this.size, this.level);

      for (int one : cells) {
         if (one == cell) {
            return false;
         }
      }

      return true;
   }

   /** The square around a list begins with a whole column of every level that shares it. */
   private static int cell(int column, int size, int level) {
      return (column / size >> level) << 16 | column % size >> level;
   }

   /** area: how many blocks of land lie below it. cells: the ones with the most blocks first. */
   private record Plant(int tree, int place, int area, int blocks, int[] cells) {
      static Plant of(Groves.Grove grove, int tree, int level) {
         int size = grove.size();
         int from = grove.starts()[tree];
         int end = grove.starts()[tree + 1];
         int[] cells = new int[end - from];
         int[] sums = new int[end - from];
         int count = 0;
         int area = 0;
         int blocks = 0;
         int last = -1;

         // The blocks of a list are sorted by columns.
         for (int i = from; i < end; i++) {
            int run = grove.runs()[i];
            int column = Groves.Grove.column(run);
            int length = Groves.Grove.length(run);
            int cell = cell(column, size, level);
            int at = 0;

            while (at < count && cells[at] != cell) {
               at++;
            }

            count = Math.max(count, at + 1);
            cells[at] = cell;
            sums[at] += length;
            blocks += length;
            area += column == last ? 0 : 1;
            last = column;
         }

         for (int i = 1; i < count; i++) {
            for (int k = i; k > 0 && sums[k] > sums[k - 1]; k--) {
               int sum = sums[k];
               int cell = cells[k];
               sums[k] = sums[k - 1];
               cells[k] = cells[k - 1];
               sums[k - 1] = sum;
               cells[k - 1] = cell;
            }
         }

         int foot = grove.feet()[tree];
         return new Plant(tree, spread(foot / size) << 1 | spread(foot % size), area, blocks, Arrays.copyOf(cells, count));
      }

      /** Every second bit. */
      private static int spread(int place) {
         int all = 0;

         for (int bit = 0; bit < 8; bit++) {
            all |= (place >> bit & 1) << 2 * bit;
         }

         return all;
      }
   }
}
