package dev.uranium.distant;

import dev.uranium.mixin.UraniumMixinPlugin;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.Nullable;

/**
 * Explored land keeps only the uppermost leaves of each column. A spruce has air between its rings, so all lower ones are missing, and a bare trunk with a few flat rings was left. Here
 * the leaves of such a tree go down to the lowest ring that is known of it. The file stays as it is, so this also works for land explored long ago.
 */
final class SeenCrowns {
   static final String NAME = "distant.seen_crowns";
   /** The part of the settings. Only tests change it later. */
   static boolean on = UraniumMixinPlugin.states().isOn(NAME);
   /** Coarser land draws its crowns down to the ground anyway. */
   static final int LAST_LEVEL = 2;
   /** All columns are as they are in the file. */
   static final Ends SAME = new Ends(new short[0], new long[0]);
   private static final int SIZE = 32;
   /** So many columns around a square have a say, so that a tree is the same on both sides of a border. REACH + NEAR fit into it. */
   private static final int AROUND = 8;
   private static final int WIDE = SIZE + 2 * AROUND;
   /** So far from the top of a tree its rings are looked for. */
   private static final int REACH = 5;
   /** From one column to the next the rings of a tree lie at most so much deeper. What is further below is another tree at the foot of a cliff. */
   private static final int DROP = 8;
   /** In the wider columns of coarser land. */
   private static final int COARSE_REACH = 1;
   private static final int NEAR = 2;
   /** With a smaller share of them nobody asks whether a kind of leaves has rings. */
   private static final float MAYBE = 0.3F;
   /** Of a whole square, where trees touch others of another height. */
   private static final float SURE = 0.28F;
   /** So many of the steps nearby have to have air below. Of spruces it is nearly always more than 0.6, of oaks less than 0.3. */
   private static final float SHARE = 0.6F;
   /** Rings as wide as the lowest known one hide below it. Where it is so close to the ground, the tree has leaves nearly down to it, else its trunk may be bare. */
   private static final int LOW = 6;
   private static final int FOOT = 3;

   /**
    * For the columns of a piece as LandTile has them, also the row around it. under: where the leaves end below. air: a bit for each height below the crown, counted from it, that has
    * no leaves.
    */
   record Ends(short[] under, long[] air) {
   }

   interface Squares {
      @Nullable Surface at(int x, int z);
   }

   private SeenCrowns() {
   }

   /**
    * How the leaves of each column of a piece go on below. around: the square of the piece and those beside it, all of its level, from -1 to 1. fine: the squares of level 0 below the
    * piece, from its corner on.
    */
   static Ends close(int level, Squares around, Squares fine) {
      Block[] kind = new Block[WIDE * WIDE];
      int[] crown = new int[WIDE * WIDE];
      int[] under = new int[WIDE * WIDE];
      int[] surface = new int[WIDE * WIDE];
      boolean[] trunk = new boolean[WIDE * WIDE];
      Arrays.fill(crown, LandTile.NONE);
      Arrays.fill(under, LandTile.NONE);
      Arrays.fill(surface, LandTile.NONE);

      for (int squareX = -1; squareX <= 1; squareX++) {
         for (int squareZ = -1; squareZ <= 1; squareZ++) {
            Surface square = around.at(squareX, squareZ);
            if (square != null) {
               int atX = AROUND + squareX * SIZE;
               int atZ = AROUND + squareZ * SIZE;

               for (int x = Math.max(0, atX); x < Math.min(WIDE, atX + SIZE); x++) {
                  for (int z = Math.max(0, atZ); z < Math.min(WIDE, atZ + SIZE); z++) {
                     int from = square.index(x - atX, z - atZ);
                     int to = x * WIDE + z;
                     if (square.isKnown(from)) {
                        kind[to] = kind(square, from);
                        surface[to] = Math.max(square.ground[from], square.water[from]);
                        if (square.cover[from] > 0.0F) {
                           crown[to] = square.crown[from];
                           under[to] = square.under[from];
                           trunk[to] = square.trunk[from] != null;
                        }
                     }
                  }
               }
            }
         }
      }

      byte[] steps = steps(level, kind, crown, under);
      boolean some = false;

      for (byte step : steps) {
         some |= step > 1;
      }

      if (some && level > 0) {
         some = keepRinged(level, kind, steps, fine);
      }

      if (!some) {
         return SAME;
      }

      int[] low = lowest(level == 0 ? REACH : COARSE_REACH, kind, crown);
      int[] end = under.clone();
      boolean isClosed = false;

      // One column more than the piece has on each side: the outside of a crown is where the next column has no leaves.
      for (int x = AROUND - 2; x <= AROUND + SIZE + 1; x++) {
         for (int z = AROUND - 2; z <= AROUND + SIZE + 1; z++) {
            int i = x * WIDE + z;
            if (kind[i] != null && (level > 0 || hasRings(steps, i))) {
               // Never into the ground, on a slope the lowest ring can be deeper than that.
               // A wider column holds the outside of a crown as well, which stays where it is.
               int down = Math.max(level > 0 ? Math.round((low[i] + under[i]) / 2.0F) : low[i], surface[i] + 2);
               if (low[i] < crown[i] && down > surface[i] + FOOT && down <= surface[i] + LOW) {
                  down = surface[i] + FOOT;
               }

               isClosed |= down < under[i];
               end[i] = Math.min(under[i], down);
            }
         }
      }

      if (!isClosed) {
         return SAME;
      }

      Ends ends = new Ends(new short[34 * 34], new long[34 * 34]);

      for (int column = 0; column < 34 * 34; column++) {
         int i = (column / 34 + AROUND - 1) * WIDE + column % 34 + AROUND - 1;
         ends.under[column] = (short)(end[i] < under[i] ? end[i] : LandTile.NONE);
         if (level == 0 && !trunk[i]) {
            for (int y = under[i] - 1; y >= end[i] && crown[i] - y < 64; y -= 2) {
               // Outside a ring and air take turns, as in the game. What is behind other leaves stays closed.
               if (isOutside(crown, end, surface, i, y)) {
                  ends.air[column] |= 1L << crown[i] - y;
               }
            }
         }
      }

      return ends;
   }

   /**
    * Averaged columns of many oaks and jungle trees look like rings, too. So one square of level 0 is asked for each kind of leaves, the one with the most of them: there it is certain.
    * All other leaves are taken out.
    */
   private static boolean keepRinged(int level, Block[] kind, byte[] steps, Squares fine) {
      int wide = SIZE >> level;
      Map<Block, int[]> found = new HashMap<>();

      for (int x = 0; x < SIZE; x++) {
         for (int z = 0; z < SIZE; z++) {
            int i = (x + AROUND) * WIDE + z + AROUND;
            if (steps[i] > 0) {
               // The last two: all steps, those with air.
               int[] count = found.computeIfAbsent(kind[i], key -> new int[(1 << 2 * level) + 2]);
               count[count.length - 2]++;
               if (steps[i] > 1) {
                  count[count.length - 1]++;
                  count[(x / wide << level) + z / wide]++;
               }
            }
         }
      }

      Set<Block> ringed = new HashSet<>();
      found.forEach((block, count) -> {
         int open = count[count.length - 1];
         if (open > 0 && open >= MAYBE * count[count.length - 2]) {
            int most = 0;

            for (int i = 1; i < count.length - 2; i++) {
               most = count[i] > count[most] ? i : most;
            }

            Surface square = fine.at(most >> level, most & (1 << level) - 1);
            if (square != null && isRinged(square, block)) {
               ringed.add(block);
            }
         }
      });

      for (int i = 0; i < kind.length && !ringed.isEmpty(); i++) {
         if (kind[i] != null && !ringed.contains(kind[i])) {
            kind[i] = null;
         }
      }

      return !ringed.isEmpty();
   }

   private static boolean is(Surface square, int i, Block block) {
      BlockState leaves = square.leaves[i];
      return leaves != null && leaves.getBlock() == block && kind(square, i) == block;
   }

   private static boolean isRinged(Surface square, Block block) {
      int steps = 0;
      int open = 0;

      for (int x = 1; x < SIZE - 1; x++) {
         for (int z = 1; z < SIZE - 1; z++) {
            int i = square.index(x, z);
            if (is(square, i, block)) {
               int lowest = square.crown[i];

               for (int beside = 0; beside < 9; beside++) {
                  int j = square.index(x + beside / 3 - 1, z + beside % 3 - 1);
                  if (square.crown[j] < lowest && square.crown[j] >= square.crown[i] - DROP && is(square, j, block)) {
                     lowest = square.crown[j];
                  }
               }

               steps += lowest < square.crown[i] ? 1 : 0;
               open += square.crown[i] == square.under[i] && lowest < square.under[i] - 1 ? 1 : 0;
            }
         }
      }

      return steps > 0 && open >= SURE * steps;
   }

   private static boolean isOutside(int[] crown, int[] end, int[] surface, int i, int y) {
      for (int beside = 0; beside < 4; beside++) {
         int j = i + (beside == 0 ? 1 : beside == 1 ? -1 : beside == 2 ? WIDE : -WIDE);
         if (y > surface[j] && (y > crown[j] || y < end[j])) {
            return true;
         }
      }

      return false;
   }

   /** Leaves that grew. Those that a player has placed stay as they are. */
   private static @Nullable Block kind(Surface square, int i) {
      BlockState leaves = square.leaves[i];
      return square.isKnown(i) && square.cover[i] > 0.0F && leaves != null && leaves.is(BlockTags.LEAVES)
            && leaves.hasProperty(BlockStateProperties.PERSISTENT) && !leaves.getValue(BlockStateProperties.PERSISTENT)
         ? leaves.getBlock()
         : null;
   }

   /** The lowest crown that one gets to from each column, over columns of the same tree that never rise. */
   private static int[] lowest(int reach, Block[] kind, int[] crown) {
      int[] low = crown.clone();

      int[] trees = new int[WIDE * WIDE];
      int count = 0;

      for (int x = 1; x < WIDE - 1; x++) {
         for (int z = 1; z < WIDE - 1; z++) {
            if (kind[x * WIDE + z] != null) {
               trees[count++] = x * WIDE + z;
            }
         }
      }

      for (int step = 0; step < reach; step++) {
         int[] next = low.clone();

         for (int number = 0; number < count; number++) {
            int i = trees[number];

            for (int beside = 0; beside < 9; beside++) {
               int j = i + (beside / 3 - 1) * WIDE + beside % 3 - 1;
               if (kind[j] == kind[i] && crown[j] <= crown[i] && crown[j] >= crown[i] - DROP) {
                  next[i] = Math.min(next[i], low[j]);
               }
            }
         }

         low = next;
      }

      return low;
   }

   /** For each column: 0 if no crown beside it lies lower, 1 if one does, 2 if there is air between the two as well. */
   private static byte[] steps(int level, Block[] kind, int[] crown, int[] under) {
      byte[] steps = new byte[WIDE * WIDE];

      for (int x = 1; x < WIDE - 1; x++) {
         for (int z = 1; z < WIDE - 1; z++) {
            int i = x * WIDE + z;
            if (kind[i] != null) {
               int lowest = crown[i];

               for (int beside = 0; beside < 9; beside++) {
                  int j = i + (beside / 3 - 1) * WIDE + beside % 3 - 1;
                  if (kind[j] == kind[i] && crown[j] >= crown[i] - DROP) {
                     lowest = Math.min(lowest, crown[j]);
                  }
               }

               boolean open = level == 0 ? crown[i] == under[i] && lowest < under[i] - 1 : lowest < under[i] - 1;
               steps[i] = (byte)(lowest == crown[i] ? 0 : open ? 2 : 1);
            }
         }
      }

      return steps;
   }

   /** Whether the crown nearby is made of thin rings that lie further down the wider they are, with air in between. The steps of an oak or an acacia touch each other. */
   private static boolean hasRings(byte[] steps, int i) {
      int all = 0;
      int open = 0;

      for (int x = -NEAR; x <= NEAR; x++) {
         for (int z = -NEAR; z <= NEAR; z++) {
            int step = steps[i + x * WIDE + z];
            all += step > 0 ? 1 : 0;
            open += step > 1 ? 1 : 0;
         }
      }

      return all > 0 && open >= SHARE * all;
   }
}
