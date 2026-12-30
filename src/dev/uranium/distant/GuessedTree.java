package dev.uranium.distant;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.featuresize.FeatureSize;
import org.jspecify.annotations.Nullable;

/**
 * One tree of a sample that simple pieces take their forests from, in the columns of one level. Each column has one piece of crown, from under to top above the ground of the foot,
 * and the one of the trunk has the trunk below it. So rings of branches can't be shown one by one: what would hang in the air without a way to the trunk is closed up to the rest of the
 * crown, or left out.
 */
final class GuessedTree {
   /** So much air inside of a column still belongs to one crown, as between the rings of a spruce or the branches of an oak. */
   private static final int GAP = 1;
   /** So much air is filled where a part of the crown would hang alone without it. */
   static final int CLOSED = 6;
   /** No tree asks for more free room around its trunk, in blocks. */
   private static final int MOST_ROOM = 4;
   private static final int NEVER = Integer.MAX_VALUE;
   /** Its place in the list of its sample, the same for all levels. -1 for what has no foot. */
   int number = -1;
   /** Only for reserves: the trees whose crowns are above its foot. */
   int[] below = {};
   /** How high each of them is there, above its own ground. */
   int[] belowTop = {};
   final int footX;
   final int footZ;
   int cells;
   /** In columns from the foot. */
   final byte[] x;
   final byte[] z;
   final short[] under;
   final short[] top;
   final BlockState[] leaves;
   final @Nullable BlockState[] stem;
   final float[] cover;
   int minX;
   int minZ;
   int maxX;
   int maxZ;
   /** From which height above its foot on the game wants this tree to have free room so many blocks around it, by the distance. Null if it isn't known. */
   private int @Nullable [] room;
   /** The least height to which the game cuts it where the room above ends, or NEVER. */
   private int clipped = NEVER;

   /** The same tree half a square further along both sides. wide: columns to a side of the square. */
   private GuessedTree(GuessedTree tree, int wide) {
      this.footX = (tree.footX + wide / 2) % wide;
      this.footZ = (tree.footZ + wide / 2) % wide;
      this.cells = tree.cells;
      this.x = tree.x;
      this.z = tree.z;
      this.under = tree.under;
      this.top = tree.top;
      this.leaves = tree.leaves;
      this.stem = tree.stem;
      this.cover = tree.cover;
      this.minX = tree.minX;
      this.minZ = tree.minZ;
      this.maxX = tree.maxX;
      this.maxZ = tree.maxZ;
      this.room = tree.room;
      this.clipped = tree.clipped;
   }

   private GuessedTree(int footX, int footZ, int cells) {
      this.footX = footX;
      this.footZ = footZ;
      this.cells = cells;
      this.x = new byte[cells];
      this.z = new byte[cells];
      this.under = new short[cells];
      this.top = new short[cells];
      this.leaves = new BlockState[cells];
      this.stem = new BlockState[cells];
      this.cover = new float[cells];
   }

   /** What one tree has in one column: how many blocks at each height, and one of them. */
   private static final class Cell {
      final byte[] counts = new byte[PlantWorld.TALL + 1];
      final BlockState[] blocks = new BlockState[PlantWorld.TALL + 1];
      @Nullable BlockState stem;
      int under;
      int top;
      boolean isReached;
   }

   /**
    * All trees that grew in a sample. needed: so many blocks of a cell have to be there so that all of it is, by the same rule as for finished pieces. Those of several trees count
    * together, or a thick forest would get gaps where they meet.
    */
   static GuessedTree[] find(PlantWorld world, int[] treeOf, int surface, int step, int needed, Predicate<BlockState> isThick) {
      int size = world.size();
      int wide = size / step;
      byte[] all = new byte[wide * wide * (PlantWorld.TALL + 1)];
      boolean[] covered = new boolean[size * size];
      boolean[] hasStem = new boolean[wide * wide];
      List<Map<Integer, Cell>> trees = new ArrayList<>();
      int[] tallest = new int[world.trees()];

      for (int tree = 0; tree < world.trees(); tree++) {
         trees.add(new TreeMap<>());
      }

      // What has no foot, such as an iceberg, stands in each column on its own.
      Map<Integer, Cell> loose = new TreeMap<>();

      for (int column = 0; column < size * size; column++) {
         int at = column / size / step * wide + column % size / step;

         for (int y = Math.min(world.highest(column) - surface, PlantWorld.TALL); y > 0; y--) {
            BlockState block = world.grown(column, surface + y);
            int tree = treeOf[column * PlantWorld.TALL + y - 1];
            if (!isThick.test(block)) {
               continue;
            }

            covered[column] = true;
            all[at * (PlantWorld.TALL + 1) + y]++;
            boolean isLog = LandPlants.isStem(block);
            boolean stands = tree >= 0 && world.foot(tree) != Groves.Grove.NO_FOOT;
            Cell cell = (stands ? trees.get(tree) : loose).computeIfAbsent(at, any -> new Cell());
            cell.counts[y]++;
            if (cell.blocks[y] == null || !isLog) {
               cell.blocks[y] = block;
            }

            if (isLog && y <= 2) {
               cell.stem = LandPlants.upright(block);
               hasStem[at] = true;
            }

            if (stands && isLog) {
               tallest[tree] = Math.max(tallest[tree], y);
            }
         }
      }

      float[] cover = new float[wide * wide];

      for (int column = 0; column < size * size; column++) {
         cover[column / size / step * wide + column % size / step] += covered[column] ? 1.0F / (step * step) : 0.0F;
      }

      List<GuessedTree> found = new ArrayList<>();

      for (int tree = 0; tree < trees.size(); tree++) {
         Map<Integer, Cell> cells = trees.get(tree);
         if (!cells.isEmpty()) {
            int foot = world.foot(tree);
            int footX = foot / size / step;
            int footZ = foot % size / step;
            cells.forEach((at, cell) -> measure(cell, all, at, needed, hasStem[at]));
            Cell trunk = cells.get(footX * wide + footZ);
            if (trunk != null && trunk.top == 0 && cells.values().stream().anyMatch(cell -> cell.top > 0)) {
               // Too thin for this level, but the rest of the tree is there.
               measure(trunk, trunk.counts, 0, 1, false);
            }

            connect(cells, wide);
            GuessedTree guessed = of(cells, footX, footZ, wide, step, cover);
            guessed.number = tree;
            guessed.setRoom(world.feature(tree), tallest[tree]);
            found.add(guessed);
         }
      }

      loose.forEach((at, cell) -> {
         measure(cell, all, at, needed, hasStem[at]);
         GuessedTree guessed = of(Map.of(at, cell), at / wide, at % wide, wide, step, cover);
         if (guessed.cells > 0) {
            found.add(guessed);
         }
      });
      return found.toArray(GuessedTree[]::new);
   }

   /** The uppermost piece of crown of a cell: from its highest layer that is full enough down to where there is air below it. */
   private static void measure(Cell cell, byte[] all, int at, int needed, boolean hasStem) {
      int from = at * (PlantWorld.TALL + 1);
      if (hasStem) {
         int most = 0;

         for (int y = 1; y <= PlantWorld.TALL; y++) {
            most = Math.max(most, all[from + y]);
         }

         // A small tree whose crown fills no cell to a half would be a bare trunk.
         needed = Math.min(needed, Math.max(needed / 2, most));
      }

      int top = PlantWorld.TALL;

      while (top > 0 && (cell.counts[top] == 0 || all[from + top] < needed)) {
         top--;
      }

      cell.top = top;
      cell.under = top;

      for (int y = top - 1, air = 0; y > 0 && air <= GAP; y--) {
         if (cell.counts[y] > 0 && all[from + y] >= needed) {
            air = 0;
            cell.under = LandPlants.isStem(cell.blocks[y]) ? cell.under : y;
         } else {
            air++;
         }
      }
   }

   /** Closes what is between the parts of a crown, from the trunk outwards, until all of it hangs together. */
   private static void connect(Map<Integer, Cell> cells, int wide) {
      ArrayDeque<Integer> open = new ArrayDeque<>();
      cells.values().removeIf(cell -> cell.top == 0);
      cells.forEach((at, cell) -> {
         if (cell.stem != null) {
            cell.isReached = true;
            open.add(at);
         }
      });
      if (open.isEmpty()) {
         // On roots, or its trunk is too thin for this level: the highest part is the middle.
         cells.entrySet().stream().max(Map.Entry.comparingByValue((a, b) -> Integer.compare(a.top, b.top))).ifPresent(entry -> {
            entry.getValue().isReached = true;
            open.add(entry.getKey());
         });
      }

      while (true) {
         while (!open.isEmpty()) {
            int at = open.poll();
            Cell cell = cells.get(at);

            for (int side = 0; side < 9; side++) {
               int beside = beside(at, side, wide);
               Cell next = cells.get(beside);
               if (next != null && !next.isReached && gap(cell, next) <= 0) {
                  next.isReached = true;
                  open.add(beside);
               }
            }
         }

         int least = CLOSED + 1;
         int leastAt = -1;
         Cell from = null;

         for (Map.Entry<Integer, Cell> entry : cells.entrySet()) {
            if (!entry.getValue().isReached) {
               for (int side = 0; side < 9; side++) {
                  Cell next = cells.get(beside(entry.getKey(), side, wide));
                  if (next != null && next.isReached && gap(next, entry.getValue()) < least) {
                     least = gap(next, entry.getValue());
                     leastAt = entry.getKey();
                     from = next;
                  }
               }
            }
         }

         if (from == null) {
            break;
         }

         Cell cell = cells.get(leastAt);
         if (cell.top < from.under) {
            from.under = cell.top;
         } else {
            cell.under = from.top;
         }

         cell.isReached = true;
         open.add(leastAt);
      }

      cells.values().removeIf(cell -> !cell.isReached);
   }

   /** How much air is between two pieces of crown side by side, 0 or less if they touch, also from corner to corner. */
   private static int gap(Cell a, Cell b) {
      return Math.max(low(a) - b.top, low(b) - a.top) - 1;
   }

   private static int low(Cell cell) {
      return cell.stem == null ? cell.under : 1;
   }

   private static int beside(int at, int side, int wide) {
      return Math.floorMod(at / wide + side / 3 - 1, wide) * wide + Math.floorMod(at % wide + side % 3 - 1, wide);
   }

   private static GuessedTree of(Map<Integer, Cell> cells, int footX, int footZ, int wide, int step, float[] cover) {
      GuessedTree tree = new GuessedTree(footX, footZ, cells.size());
      int count = 0;

      for (Map.Entry<Integer, Cell> entry : cells.entrySet()) {
         int at = entry.getKey();
         Cell cell = entry.getValue();
         if (cell.top > 0) {
            int x = Math.floorMod(at / wide - footX + wide / 2, wide) - wide / 2;
            int z = Math.floorMod(at % wide - footZ + wide / 2, wide) - wide / 2;
            tree.x[count] = (byte)x;
            tree.z[count] = (byte)z;
            tree.minX = Math.min(tree.minX, x);
            tree.minZ = Math.min(tree.minZ, z);
            tree.maxX = Math.max(tree.maxX, x);
            tree.maxZ = Math.max(tree.maxZ, z);
            tree.under[count] = (short)cell.under;
            tree.top[count] = (short)cell.top;
            tree.leaves[count] = step > 1 ? LandPlants.outside(cell.blocks[cell.top]) : cell.blocks[cell.top];
            tree.stem[count] = cell.stem;
            tree.cover[count++] = cover[at];
         }
      }

      tree.cells = count;
      return tree;
   }

   /** What the game asks of the ground before it plants this tree, see TreeFeature.getMaxFreeTreeHeight. */
   private void setRoom(@Nullable TreeFeature feature, int tall) {
      if (feature != null) {
         FeatureSize size = feature.minimumSize();
         this.room = new int[MOST_ROOM + 1];
         Arrays.fill(this.room, NEVER);

         for (int y = tall + 1; y >= 0; y--) {
            for (int far = Math.min(MOST_ROOM, size.getSizeAtHeight(tall, y)); far >= 0; far--) {
               this.room[far] = y;
            }
         }

         int far = MOST_ROOM;

         while (far > 0 && this.room[far] == NEVER) {
            far--;
         }

         this.room = Arrays.copyOf(this.room, far + 1);
         this.clipped = size.minClippedHeight().orElse(NEVER);
      }
   }

   /** It for the reserve, whose numbers begin at from. below and belowTop: see there. */
   GuessedTree inReserve(int wide, int from, int[] below, int[] belowTop) {
      GuessedTree tree = new GuessedTree(this, wide);
      tree.number = from + this.number;
      tree.below = below;
      tree.belowTop = belowTop;
      return tree;
   }

   int reach() {
      return Math.max(Math.max(-this.minX, this.maxX), Math.max(-this.minZ, this.maxZ));
   }

   /**
    * Whether the game would let the tree grow where this column is, which has that ground: higher ground beside it can be in its way. Only columns that every piece knows which shows
    * a part of this tree, see LandPlants.guessTrees.
    */
   boolean hasRoom(LandTile tile, int x, int z, int ground) {
      int far = this.room == null ? 0 : (this.room.length - 1 + tile.step - 1) / tile.step;
      int free = NEVER;

      for (int besideX = -far; besideX <= far; besideX++) {
         for (int besideZ = -far; besideZ <= far; besideZ++) {
            if (isKnown(x, x + besideX) && isKnown(z, z + besideZ) && (besideX | besideZ) != 0) {
               int rise = tile.ground[LandTile.index(x + besideX, z + besideZ)] - ground;
               int away = Math.max(Math.abs(besideX), Math.abs(besideZ)) * tile.step;

               for (int near = 1; near < this.room.length && rise > 0; near++) {
                  // Between two columns of a coarser level the land rises evenly.
                  int here = away <= near ? rise : away - near < tile.step ? Math.round((float)rise * near / away) : 0;
                  if (this.room[near] != NEVER && here > this.room[near]) {
                     free = Math.min(free, this.room[near] - 2);
                  }
               }
            }
         }
      }

      return free == NEVER || this.clipped != NEVER && free >= this.clipped;
   }

   /** Whether the land at a border goes up or down by more than a block for each block along. Only by columns that all pieces around know. */
   static boolean isSteep(LandTile tile, int x, int z, int ground) {
      for (int side = 0; side < 9; side++) {
         int besideX = x + side / 3 - 1;
         int besideZ = z + side % 3 - 1;
         if (isKnown(x, besideX) && isKnown(z, besideZ)) {
            int i = LandTile.index(besideX, besideZ);
            if (Math.abs(Math.max(tile.ground[i], tile.water[i]) - ground) > tile.step) {
               return true;
            }
         }
      }

      return false;
   }

   /** The land beyond a border is only known for one column. A tree that stands at one, because it reaches over it, is judged by the two columns along it, which both sides have. */
   private static boolean isKnown(int anchor, int at) {
      int inPiece = Math.floorMod(anchor, LandTile.SIZE);
      return inPiece == 0 ? at == anchor || at == anchor - 1 : inPiece == LandTile.SIZE - 1 ? at == anchor || at == anchor + 1 : at >= -1 && at <= LandTile.SIZE;
   }
}
