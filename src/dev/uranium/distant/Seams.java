package dev.uranium.distant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// Walls that are only drawn next to real chunks. Other walls may already stand in the same plane, and two faces in one place flicker: which one the card
// takes changes from pixel to pixel. So these get only the heights that nothing else covers. Together they cover what they did before, so no gap opens.
final class Seams {
   private static final int SIZE = 32;
   private static final int NOTHING = -1;
   private final LandQuads.Builder quads;
   private final Air air;
   private final int[] last = new int[LandQuads.DIRECTIONS * SIZE * SIZE];
   private int[] before = new int[4096];
   private int[] tops = new int[4096];
   private int[] bottoms = new int[4096];
   private int count;
   private final List<LandMesher.Run> runs = new ArrayList<>();
   private int used;
   private int cell;
   private int x;
   private int z;
   private int color;
   private int highest;
   private boolean water;
   private boolean glows;
   private int shade;
   private int direction;

   /** All other walls have to be there already. */
   Seams(LandQuads.Builder quads, int level, Air air) {
      this.quads = quads;
      this.air = air;
      Arrays.fill(this.last, NOTHING);

      for (int direction = 0; direction < LandQuads.DIRECTIONS; direction++) {
         if (direction != LandQuads.UP) {
            boolean alongX = direction == LandQuads.NORTH || direction == LandQuads.SOUTH;

            for (int i = 0; i < quads.count(direction); i++) {
               long quad = quads.quad(direction, i);
               // Trunks of larger columns are thinner and stand further in.
               if (level == 0 || !LandQuads.isTrunk(quad)) {
                  int cell = cell(direction, LandQuads.x(quad), LandQuads.z(quad));
                  int top = LandQuads.y(quad);
                  int bottom = top - LandQuads.tall(quad);

                  for (int along = LandQuads.width(quad) - 1; along >= 0; along--) {
                     this.cover(cell + along * (alongX ? SIZE : 1), top, bottom);
                  }
               }
            }
         }
      }
   }

   private static int cell(int direction, int x, int z) {
      return (direction * SIZE + x) * SIZE + z;
   }

   private void cover(int cell, int top, int bottom) {
      if (this.count == this.tops.length) {
         this.before = Arrays.copyOf(this.before, this.count * 2);
         this.tops = Arrays.copyOf(this.tops, this.count * 2);
         this.bottoms = Arrays.copyOf(this.bottoms, this.count * 2);
      }

      this.before[this.count] = this.last[cell];
      this.tops[this.count] = top;
      this.bottoms[this.count] = bottom;
      this.last[cell] = this.count++;
   }

   void start(int direction) {
      this.direction = direction;
      this.runs.clear();
   }

   /** The next column in the row. */
   void add(int x, int z, int top, int bottom, int color, boolean water, boolean glows) {
      this.begin(x, z, top, bottom, color, water, glows);
      this.done();
   }

   /** Like add for a column with more below, see below. Then done(). */
   void begin(int x, int z, int top, int bottom, int color, boolean water, boolean glows) {
      this.look(x, z, top, color, water, glows);
      this.closed(top, bottom, true);
   }

   /** The ground below the air of the same column. */
   void below(int top, int bottom, int color, boolean water, boolean glows) {
      this.highest = top;
      this.color = color;
      this.water = water;
      this.glows = glows;
      this.closed(top, bottom, true);
   }

   /** What is deep below the ground, see BlockMesher.deepSeams. Any number of parts of one column, the highest first, then done(). */
   void beginDeep(int x, int z, int color) {
      this.look(x, z, Integer.MIN_VALUE, color, false, false);
      this.shade = LandLight.DARK;
   }

   void deep(int top, int bottom) {
      this.cut(this.last[this.cell], top, bottom, true);
   }

   void done() {
      this.endFrom(this.used);
   }

   /** One that isn't joined with those beside it. */
   void addAlone(int x, int z, int top, int bottom, int color) {
      this.look(x, z, top, color, false, false);
      this.closed(top, bottom, false);
   }

   /**
    * Only the parts of this column that aren't open air. Below a ledge a wall would hang in the air as a thin strip, and no hole needs it:
    * where far land knows that there is air, the land around has its own walls and the ground below its own surface.
    */
   private void closed(int top, int bottom, boolean joined) {
      int upper = top;

      while (upper > bottom) {
         int next = this.air.below(this.x, this.z, upper - 1, bottom, false);
         if (next < bottom) {
            return;
         }

         int end = this.air.below(this.x, this.z, next, bottom, true);
         this.cut(this.last[this.cell], next + 1, end + 1, joined);
         upper = end + 1;
      }
   }

   boolean isOpen(int x, int z, int y) {
      return this.air.below(x, z, y, y, true) == y;
   }

   private void look(int x, int z, int top, int color, boolean water, boolean glows) {
      this.cell = cell(this.direction, x, z);
      this.x = x;
      this.z = z;
      this.highest = top;
      this.color = color;
      this.water = water;
      this.glows = glows;
      this.used = 0;
      this.shade = LandLight.OPEN;
   }

   void end() {
      this.endFrom(0);
   }

   private void endFrom(int first) {
      for (int i = first; i < this.runs.size(); i++) {
         this.runs.get(i).end(this.quads);
      }
   }

   interface Air {
      /** The next block of this column from y down that is open air, or that isn't. One below lowest if there is none. */
      int below(int x, int z, int y, int lowest, boolean isOpen);
   }

   private void cut(int from, int top, int bottom, boolean joined) {
      for (int i = from; i != NOTHING; i = this.before[i]) {
         if (this.tops[i] > bottom && this.bottoms[i] < top) {
            if (this.tops[i] < top) {
               this.cut(this.before[i], top, this.tops[i], joined);
            }

            if (this.bottoms[i] > bottom) {
               this.cut(this.before[i], this.bottoms[i], bottom, joined);
            }

            return;
         }
      }

      if (bottom < top) {
         this.cover(this.cell, top, bottom);
         if (joined) {
            if (this.used == this.runs.size()) {
               this.runs.add(new LandMesher.Run(this.direction, LandQuads.SEAM));
            }

            // Only the upper edge of the whole wall lies in the surface of the water.
            this.runs
               .get(this.used++)
               .add(this.quads, this.x, this.z, top, bottom, this.color, this.water && top == this.highest, false, this.shade, this.glows);
         } else {
            this.quads
               .add(LandQuads.SEAM, LandQuads.wall(this.direction, this.x, this.z, 1, top, bottom, this.color, false, false, 0, false), bottom, top);
         }
      }
   }
}
