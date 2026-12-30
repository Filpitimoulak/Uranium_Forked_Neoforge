package dev.uranium.client.terrain;

import java.util.Arrays;

/**
 * Which sections can a straight line from the eye reach? Lines are followed from section to section, for each of the eight corners of the world on
 * its own: there a line only ever goes on in the same three directions, so each section is finished before the next one needs it. What is known of
 * the lines are three quotients of their direction, y/x, z/x and z/y, each from a lowest to a highest value. Every opening a line has to pass makes
 * them narrower. All of it errs towards seeing: the eye is a small box, and lines that arrive on several ways are put together in one range.
 * The idea is that of portals (Luebke and Georges, 1995), with quotients instead of rectangles on the screen, so turning the head changes nothing.
 */
public final class SightSearch {
   private static final int RANGE = 6;
   private static final float INFINITE = Float.POSITIVE_INFINITY;
   /** For rounding: 24 bits of a float are far finer than this. */
   private static final float LESS = 0.9999F;
   private static final float MORE = 1.0001F;
   private int sizeX;
   private int sizeY;
   private int sizeZ;
   private boolean[] reached = new boolean[0];
   private boolean[] kept = new boolean[0];
   private Openings[] asked = new Openings[0];
   /** The lines that come into a section along x, y and z, and those that go on to the next layer along x. */
   private final Layer[] layers = {new Layer(), new Layer(), new Layer(), new Layer()};
   private int stamp;
   private final float[] ways = new float[RANGE];
   private final float[] through = new float[RANGE];
   private final float[] out = new float[RANGE];
   private final float[] near0 = new float[3];
   private final float[] near1 = new float[3];
   private final boolean[] back = new boolean[3];

   public interface Source {
      /** Places count from the lowest corner of the grid. */
      Openings at(int x, int y, int z);
   }

   private static final class Layer {
      private float[] ranges = new float[0];
      private int[] stamps = new int[0];

      private void ensure(int size) {
         if (this.stamps.length < size) {
            this.ranges = new float[size * RANGE];
            this.stamps = new int[size];
         }
      }

      private void add(int at, int stamp, float[] range) {
         float[] ranges = this.ranges;
         int to = at * RANGE;
         if (this.stamps[at] != stamp) {
            this.stamps[at] = stamp;
            System.arraycopy(range, 0, ranges, to, RANGE);
         } else {
            for (int i = 0; i < RANGE; i += 2) {
               ranges[to + i] = Math.min(ranges[to + i], range[i]);
               ranges[to + i + 1] = Math.max(ranges[to + i + 1], range[i + 1]);
            }
         }
      }
   }

   int index(int x, int y, int z) {
      return (x * this.sizeY + y) * this.sizeZ + z;
   }

   public boolean isIn(int x, int y, int z) {
      return x >= 0 && x < this.sizeX && y >= 0 && y < this.sizeY && z >= 0 && z < this.sizeZ;
   }

   public boolean isReached(int x, int y, int z) {
      return this.reached[this.index(x, y, z)];
   }

   /** Reached, or beside a section that is: a block may stand out of its own section by the size of a block. */
   public boolean isKept(int x, int y, int z) {
      return this.kept[this.index(x, y, z)];
   }

   /** What the search took this section for, null if it didn't have to look. */
   public Openings asked(int x, int y, int z) {
      return this.asked[this.index(x, y, z)];
   }

   /** The eye is somewhere in a box, in blocks from the lowest corner of the grid. The box has to touch the grid. */
   public void run(int sizeX, int sizeY, int sizeZ, double[] low, double[] high, Source source) {
      this.sizeX = sizeX;
      this.sizeY = sizeY;
      this.sizeZ = sizeZ;
      int size = sizeX * sizeY * sizeZ;
      if (this.reached.length < size) {
         this.reached = new boolean[size];
         this.kept = new boolean[size];
         this.asked = new Openings[size];
      } else {
         Arrays.fill(this.reached, false);
         Arrays.fill(this.kept, false);
         Arrays.fill(this.asked, null);
      }

      for (Layer layer : this.layers) {
         layer.ensure(Math.max(sizeY * sizeZ, 1));
      }

      int[] sizes = {sizeX, sizeY, sizeZ};
      int[] from = new int[3];
      int[] to = new int[3];

      for (int i = 0; i < 3; i++) {
         from[i] = Math.clamp((int)Math.floor(low[i] / 16.0), 0, sizes[i] - 1);
         to[i] = Math.clamp((int)Math.floor(high[i] / 16.0), 0, sizes[i] - 1);
      }

      for (int corner = 0; corner < 8; corner++) {
         this.runCorner(corner, from, to, low, high, source);
      }

      this.keep();
   }

   private void runCorner(int corner, int[] from, int[] to, double[] low, double[] high, Source source) {
      boolean backX = this.back[0] = (corner & 1) != 0;
      boolean backY = this.back[1] = (corner & 2) != 0;
      boolean backZ = this.back[2] = (corner & 4) != 0;
      int stepX = backX ? -1 : 1;
      int stepY = backY ? -1 : 1;
      int stepZ = backZ ? -1 : 1;

      for (int x = backX ? to[0] : from[0]; x >= 0 && x < this.sizeX; x += stepX) {
         // Lines along x were written for this layer by the last one, those along y and z come from the layer itself.
         int arrived = this.stamp;
         int now = ++this.stamp;
         boolean any = false;
         this.distance(0, x, low, high);
         boolean startX = x >= from[0] && x <= to[0];

         for (int y = backY ? to[1] : from[1]; y >= 0 && y < this.sizeY; y += stepY) {
            this.distance(1, y, low, high);
            boolean startXY = startX && y >= from[1] && y <= to[1];

            for (int z = backZ ? to[2] : from[2]; z >= 0 && z < this.sizeZ; z += stepZ) {
               int place = y * this.sizeZ + z;
               boolean start = startXY && z >= from[2] && z <= to[2];
               boolean alongX = this.layers[0].stamps[place] == arrived && arrived != 0;
               boolean alongY = this.layers[1].stamps[place] == now;
               boolean alongZ = this.layers[2].stamps[place] == now;
               if (start || alongX || alongY || alongZ) {
                  any = true;
                  this.distance(2, z, low, high);
                  int index = this.index(x, y, z);
                  this.reached[index] = true;
                  Openings openings = this.asked[index];
                  if (openings == null) {
                     this.asked[index] = openings = source.at(x, y, z);
                  }

                  if (openings == Openings.OPEN) {
                     // Most of the world is air. Its lines were narrowed by the very same square when they left the last section.
                     this.gather(start, alongX, alongY, alongZ, place);
                     this.goOn(openings.spaces, 0, x, y, z, now);
                     continue;
                  }

                  byte[] spaces = openings.spaces;

                  for (int space = 0; space < spaces.length; space += Openings.SPACE) {
                     if (start && holdsEye(spaces, space, x, y, z, low, high)) {
                        for (int i = 0; i < RANGE; i += 2) {
                           this.through[i] = 0.0F;
                           this.through[i + 1] = INFINITE;
                        }

                        this.goOn(spaces, space, x, y, z, now);
                     }

                     if (alongX) {
                        this.pass(0, place, spaces, space, x, y, z, now);
                     }

                     if (alongY) {
                        this.pass(1, place, spaces, space, x, y, z, now);
                     }

                     if (alongZ) {
                        this.pass(2, place, spaces, space, x, y, z, now);
                     }
                  }
               }
            }
         }

         if (!any) {
            break;
         }

         Layer layer = this.layers[0];
         this.layers[0] = this.layers[3];
         this.layers[3] = layer;
      }

      // The next corner must not take the last lines of this one for its own.
      this.stamp++;
   }

   private void gather(boolean start, boolean alongX, boolean alongY, boolean alongZ, int place) {
      float[] through = this.through;

      for (int i = 0; i < RANGE; i += 2) {
         through[i] = start ? 0.0F : INFINITE;
         through[i + 1] = start ? INFINITE : 0.0F;
      }

      if (!start) {
         for (int axis = 0; axis < 3; axis++) {
            if (axis == 0 ? alongX : axis == 1 ? alongY : alongZ) {
               float[] ranges = this.layers[axis].ranges;

               for (int i = 0, at = place * RANGE; i < RANGE; i += 2, at += 2) {
                  through[i] = Math.min(through[i], ranges[at]);
                  through[i + 1] = Math.max(through[i + 1], ranges[at + 1]);
               }
            }
         }
      }
   }

   /** How far away the nearer end of a section is along an axis, for the eye that is nearest to it and the one that is farthest. */
   private void distance(int axis, int place, double[] low, double[] high) {
      if (this.back[axis]) {
         this.near0[axis] = (float)(low[axis] - (place + 1) * 16);
         this.near1[axis] = (float)(high[axis] - (place + 1) * 16);
      } else {
         this.near0[axis] = (float)(place * 16 - high[axis]);
         this.near1[axis] = (float)(place * 16 - low[axis]);
      }
   }

   private static boolean holdsEye(byte[] spaces, int space, int x, int y, int z, double[] low, double[] high) {
      return low[0] <= x * 16 + spaces[space + 3] && high[0] >= x * 16 + spaces[space]
         && low[1] <= y * 16 + spaces[space + 4] && high[1] >= y * 16 + spaces[space + 1]
         && low[2] <= z * 16 + spaces[space + 5] && high[2] >= z * 16 + spaces[space + 2];
   }

   /** Lines that came in along an axis go into this space, if it is open there. */
   private void pass(int axis, int place, byte[] spaces, int space, int x, int y, int z, int now) {
      System.arraycopy(this.layers[axis].ranges, place * RANGE, this.ways, 0, RANGE);
      if (this.narrow(this.ways, this.through, axis, false, spaces, space)) {
         this.goOn(spaces, space, x, y, z, now);
      }
   }

   private void goOn(byte[] spaces, int space, int x, int y, int z, int now) {
      int nextX = x + (this.back[0] ? -1 : 1);
      int nextY = y + (this.back[1] ? -1 : 1);
      int nextZ = z + (this.back[2] ? -1 : 1);
      if (nextX >= 0 && nextX < this.sizeX && this.narrow(this.through, this.out, 0, true, spaces, space)) {
         this.layers[3].add(y * this.sizeZ + z, now, this.out);
      }

      if (nextY >= 0 && nextY < this.sizeY && this.narrow(this.through, this.out, 1, true, spaces, space)) {
         this.layers[1].add(nextY * this.sizeZ + z, now, this.out);
      }

      if (nextZ >= 0 && nextZ < this.sizeZ && this.narrow(this.through, this.out, 2, true, spaces, space)) {
         this.layers[2].add(y * this.sizeZ + nextZ, now, this.out);
      }
   }

   /** Only the lines that go through the opening of this space on one of its faces. False if there are none. */
   private boolean narrow(float[] in, float[] out, int axis, boolean far, byte[] spaces, int space) {
      int at = space + Openings.FACES + (far != this.back[axis] ? axis + 3 : axis) * 4;
      if (spaces[at] >= spaces[at + 1]) {
         return false;
      }

      float plane0 = this.near0[axis] + (far ? 16 : 0);
      float plane1 = this.near1[axis] + (far ? 16 : 0);
      if (plane1 <= 0.0F) {
         return false;
      }

      int first = axis == 0 ? 1 : 0;
      int second = axis == 2 ? 1 : 2;
      float low1 = this.lowest(first, spaces[at], spaces[at + 1]);
      float high1 = this.highest(first, spaces[at], spaces[at + 1]);
      float low2 = this.lowest(second, spaces[at + 2], spaces[at + 3]);
      float high2 = this.highest(second, spaces[at + 2], spaces[at + 3]);
      if (high1 < 0.0F || high2 < 0.0F) {
         return false;
      }

      // Now as quotients to the way along the axis itself.
      low1 = low1 <= 0.0F ? 0.0F : low1 / plane1 * LESS;
      low2 = low2 <= 0.0F ? 0.0F : low2 / plane1 * LESS;
      high1 = plane0 <= 0.0F ? INFINITE : high1 / plane0 * MORE;
      high2 = plane0 <= 0.0F ? INFINITE : high2 / plane0 * MORE;
      System.arraycopy(in, 0, out, 0, RANGE);
      if (axis == 0) {
         limit(out, 0, low1, high1);
         limit(out, 2, low2, high2);
      } else if (axis == 1) {
         limit(out, 0, 1.0F / high1, 1.0F / low1);
         limit(out, 4, low2, high2);
      } else {
         limit(out, 2, 1.0F / high1, 1.0F / low1);
         limit(out, 4, 1.0F / high2, 1.0F / low2);
      }

      // z/x is y/x times z/y. Nothing times infinite is no number, and then no comparison holds.
      limit(out, 2, out[0] * out[4] * LESS, out[1] * out[5] * MORE);
      limit(out, 0, out[2] / out[5] * LESS, out[3] / out[4] * MORE);
      limit(out, 4, out[2] / out[1] * LESS, out[3] / out[0] * MORE);
      return out[0] <= out[1] && out[2] <= out[3] && out[4] <= out[5];
   }

   private float lowest(int axis, int from, int to) {
      return this.near0[axis] + (this.back[axis] ? 16 - to : from);
   }

   private float highest(int axis, int from, int to) {
      return this.near1[axis] + (this.back[axis] ? 16 - from : to);
   }

   private static void limit(float[] range, int at, float low, float high) {
      if (low > range[at]) {
         range[at] = low;
      }

      if (high < range[at + 1]) {
         range[at + 1] = high;
      }
   }

   private void keep() {
      for (int x = 0; x < this.sizeX; x++) {
         for (int y = 0; y < this.sizeY; y++) {
            for (int z = 0; z < this.sizeZ; z++) {
               if (this.reached[this.index(x, y, z)]) {
                  for (int i = Math.max(x - 1, 0); i <= Math.min(x + 1, this.sizeX - 1); i++) {
                     for (int j = Math.max(y - 1, 0); j <= Math.min(y + 1, this.sizeY - 1); j++) {
                        int row = this.index(i, j, 0);
                        Arrays.fill(this.kept, row + Math.max(z - 1, 0), row + Math.min(z + 1, this.sizeZ - 1) + 1, true);
                     }
                  }
               }
            }
         }
      }
   }
}
