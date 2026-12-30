package dev.uranium.client.mesh;

import java.util.BitSet;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.Direction;

public final class SectionVisibility {
   private static final int ROWS = 256;
   private static final Direction[] DIRECTIONS = Direction.values();
   private final int[] open = new int[256];
   private final int[] pending = new int[256];
   private final int[] queue = new int[256];

   public void resolve(BitSet opaque, SectionVisibility.Output output) {
      long[] words = opaque.toLongArray();

      for (int row = 0; row < 256; row++) {
         int word = row >> 2;
         int solid = word < words.length ? (int)(words[word] >>> ((row & 3) << 4)) & 65535 : 0;
         this.open[row] = ~solid & 65535;
      }

      for (int row = 0; row < 256; row++) {
         int y = row >> 4;
         int z = row & 15;
         boolean edgeRow = y == 0 || y == 15 || z == 0 || z == 15;
         int starts = edgeRow ? 65535 : 32769;

         while ((this.open[row] & starts) != 0) {
            output.accept(this.fill(row, Integer.lowestOneBit(this.open[row] & starts)));
         }
      }
   }

   private Set<Direction> fill(int startRow, int startBit) {
      int faces = 0;
      int head = 0;
      int queued = 1;
      this.pending[startRow] = startBit;
      this.queue[0] = startRow;

      while (queued > 0) {
         int row = this.queue[head];
         head = head + 1 & 0xFF;
         queued--;
         int reached = spread(this.pending[row], this.open[row]);
         this.pending[row] = 0;
         if (reached != 0) {
            this.open[row] = this.open[row] & ~reached;
            int y = row >> 4;
            int z = row & 15;
            faces |= (reached & 1) != 0 ? 1 << Direction.WEST.ordinal() : 0;
            faces |= (reached & 32768) != 0 ? 1 << Direction.EAST.ordinal() : 0;
            if (y == 0) {
               faces |= 1 << Direction.DOWN.ordinal();
            } else {
               queued = this.offer(row - 16, reached, head, queued);
            }

            if (y == 15) {
               faces |= 1 << Direction.UP.ordinal();
            } else {
               queued = this.offer(row + 16, reached, head, queued);
            }

            if (z == 0) {
               faces |= 1 << Direction.NORTH.ordinal();
            } else {
               queued = this.offer(row - 1, reached, head, queued);
            }

            if (z == 15) {
               faces |= 1 << Direction.SOUTH.ordinal();
            } else {
               queued = this.offer(row + 1, reached, head, queued);
            }
         }
      }

      Set<Direction> result = EnumSet.noneOf(Direction.class);

      for (Direction direction : DIRECTIONS) {
         if ((faces & 1 << direction.ordinal()) != 0) {
            result.add(direction);
         }
      }

      return result;
   }

   private int offer(int row, int reached, int head, int queued) {
      int bits = reached & this.open[row];
      if (bits == 0) {
         return queued;
      }

      if (this.pending[row] == 0) {
         this.queue[head + queued & 0xFF] = row;
         queued++;
      }

      this.pending[row] = this.pending[row] | bits;
      return queued;
   }

   private static int spread(int seeds, int open) {
      int up = seeds & open;
      int down = up;
      int upPath = open;
      int downPath = open;

      for (int step = 1; step < 16; step <<= 1) {
         up |= upPath & up << step;
         upPath &= upPath << step;
         down |= downPath & down >>> step;
         downPath &= downPath >>> step;
      }

      return up | down;
   }

   public interface Output {
      void accept(Set<Direction> var1);
   }
}
