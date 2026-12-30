package dev.uranium.client.terrain;

import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/**
 * The open spaces of a chunk section, each with the rectangle it opens on every face. The game only knows whether some way leads from one face to
 * another; with the rectangles NarrowSight can tell where a line of sight has to go through. A space is a box (six numbers) and six rectangles.
 */
public final class Openings {
   static final int SPACE = 30;
   static final int FACES = 6;
   /** More spaces than this are joined into the last one. That makes it look more open than it is, never less. */
   private static final int MOST = 12;
   public static final Openings OPEN = new Openings(whole());
   private static final ThreadLocal<Openings.Fill> FILLS = ThreadLocal.withInitial(Openings.Fill::new);
   /** For each space: x0 y0 z0 x1 y1 z1, then for the faces west, down, north, east, up, south: from and to on the two other axes. Empty: from 16 to 0. */
   final byte[] spaces;

   private Openings(byte[] spaces) {
      this.spaces = spaces;
   }

   private static byte[] whole() {
      byte[] space = new byte[SPACE];

      for (int i = 3; i < 6; i++) {
         space[i] = 16;
      }

      for (int i = FACES; i < SPACE; i += 2) {
         space[i + 1] = 16;
      }

      return space;
   }

   /** The words are those of the game's VisGraph: a bit for each block that nothing can be seen through, x + z * 16 + y * 256. */
   public static Openings of(long[] opaque) {
      return opaque.length == 0 ? OPEN : FILLS.get().run(opaque);
   }

   public boolean same(Openings other) {
      return this == other || Arrays.equals(this.spaces, other.spaces);
   }

   public interface Holder {
      @Nullable Openings uranium$openings();

      default void uranium$setOpenings(Openings openings) {
      }
   }

   private static final class Fill {
      private final int[] open = new int[256];
      private final int[] pending = new int[256];
      private final int[] queue = new int[256];
      private final byte[] spaces = new byte[(MOST + 1) * SPACE];
      private final byte[] space = new byte[SPACE];

      private Openings run(long[] opaque) {
         for (int row = 0; row < 256; row++) {
            int word = row >> 2;
            this.open[row] = word < opaque.length ? ~(int)(opaque[word] >>> ((row & 3) << 4)) & 65535 : 65535;
         }

         // The first place is for all spaces that reach no face: nobody looks out of them.
         clear(this.spaces, 0);
         int count = 1;

         for (int row = 0; row < 256; row++) {
            while (this.open[row] != 0) {
               clear(this.space, 0);
               if (!this.fill(row, Integer.lowestOneBit(this.open[row]))) {
                  join(this.spaces, 0, this.space);
               } else if (count <= MOST) {
                  System.arraycopy(this.space, 0, this.spaces, count++ * SPACE, SPACE);
               } else {
                  join(this.spaces, MOST * SPACE, this.space);
               }
            }
         }

         int first = this.spaces[3] == 0 ? SPACE : 0;
         return new Openings(Arrays.copyOfRange(this.spaces, first, count * SPACE));
      }

      private static void clear(byte[] spaces, int at) {
         for (int i = 0; i < SPACE; i++) {
            boolean end = i < FACES ? i >= 3 : (i & 1) != 0;
            spaces[at + i] = (byte)(end ? 0 : 16);
         }
      }

      private static void join(byte[] spaces, int at, byte[] other) {
         for (int i = 0; i < SPACE; i++) {
            boolean end = i < FACES ? i >= 3 : (i & 1) != 0;
            spaces[at + i] = (byte)(end ? Math.max(spaces[at + i], other[i]) : Math.min(spaces[at + i], other[i]));
         }
      }

      private boolean fill(int startRow, int startBit) {
         int head = 0;
         int queued = 1;
         boolean out = false;
         this.pending[startRow] = startBit;
         this.queue[0] = startRow;

         while (queued > 0) {
            int row = this.queue[head];
            head = head + 1 & 255;
            queued--;
            int reached = spread(this.pending[row], this.open[row]);
            this.pending[row] = 0;
            if (reached == 0) {
               continue;
            }

            this.open[row] &= ~reached;
            int y = row >> 4;
            int z = row & 15;
            int x0 = Integer.numberOfTrailingZeros(reached);
            int x1 = 32 - Integer.numberOfLeadingZeros(reached);
            this.widen(0, 3, x0, x1);
            this.widen(1, 4, y, y + 1);
            this.widen(2, 5, z, z + 1);
            if (x0 == 0) {
               out |= this.onFace(0, y, y + 1, z, z + 1);
            }

            if (x1 == 16) {
               out |= this.onFace(3, y, y + 1, z, z + 1);
            }

            if (y == 0) {
               out |= this.onFace(1, x0, x1, z, z + 1);
            } else {
               queued = this.offer(row - 16, reached, head, queued);
            }

            if (y == 15) {
               out |= this.onFace(4, x0, x1, z, z + 1);
            } else {
               queued = this.offer(row + 16, reached, head, queued);
            }

            if (z == 0) {
               out |= this.onFace(2, x0, x1, y, y + 1);
            } else {
               queued = this.offer(row - 1, reached, head, queued);
            }

            if (z == 15) {
               out |= this.onFace(5, x0, x1, y, y + 1);
            } else {
               queued = this.offer(row + 1, reached, head, queued);
            }
         }

         return out;
      }

      private boolean onFace(int face, int from1, int to1, int from2, int to2) {
         int at = FACES + face * 4;
         this.widen(at, at + 1, from1, to1);
         this.widen(at + 2, at + 3, from2, to2);
         return true;
      }

      private void widen(int from, int to, int low, int high) {
         byte[] space = this.space;
         if (low < space[from]) {
            space[from] = (byte)low;
         }

         if (high > space[to]) {
            space[to] = (byte)high;
         }
      }

      private int offer(int row, int reached, int head, int queued) {
         int bits = reached & this.open[row];
         if (bits != 0) {
            if (this.pending[row] == 0) {
               this.queue[head + queued & 255] = row;
               queued++;
            }

            this.pending[row] |= bits;
         }

         return queued;
      }

      /** All open cells of the row that hang together with the seeds. */
      private static int spread(int seeds, int open) {
         int now = seeds & open;
         int before;

         do {
            before = now;
            now |= (now << 1 | now >>> 1) & open;
         } while (now != before);

         return now;
      }
   }
}
