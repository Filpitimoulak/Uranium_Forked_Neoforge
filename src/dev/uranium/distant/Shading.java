package dev.uranium.distant;

import dev.uranium.mixin.UraniumMixinPlugin;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntBinaryOperator;

/**
 * Distant Shading: valleys and the foot of cliffs are a little darker, ridges a little brighter. It is worked out once, when a tile is built, and lies behind the
 * rectangles of the tile as a small picture, so that no rectangle is split for it. It comes from the heights of places in the world that don't depend on the tile:
 * tiles beside each other have the same numbers at their border. A tile looks at four distances, the next coarser one shares three of them.
 */
public final class Shading {
   public static final String NAME = "distant.shading";
   /** What players get who never chose. */
   public static final boolean USUALLY_ON = true;
   /** Coarser tiles have none: nobody sees them. */
   static final int LAST = 10;
   /** Places in one direction of a tile, each four columns wide. */
   private static final int CELLS = 8;
   private static final int PART = CELLS * CELLS / 2;
   private static final int APART = 4;
   private static final float[] SHARES = new float[]{0.5F, 1.0F, 1.0F, 0.5F};
   private static final float DARKEST = 0.35F;
   private static final float BRIGHTEST = 0.12F;
   private static final float SOON = 8.0F;
   private static final float STEEPEST = 1.5F;
   private static final int MOST_KNOWN = 16384;
   private static volatile boolean on = UraniumMixinPlugin.states().choices().get(NAME, USUALLY_ON);
   private final Heights heights;
   private final ConcurrentHashMap<Long, short[]> known = new ConcurrentHashMap<>();

   public Shading(Heights heights) {
      this.heights = heights;
   }

   public static boolean isOn() {
      return on;
   }

   /** Only for land that is made from now on. */
   public static void use(boolean on) {
      Shading.on = on;
   }

   /**
    * For each of the 8 x 8 cells the brightness of its four corners, a byte each: 128 is as bright as without it, one more or less is a 256th. First as the next
    * coarser tile has it here, then its own. The shader goes from one to the other before the tiles change, so that nobody sees a jump.
    */
   long[] picture(LandTile tile) {
      return this.picture(tile.level, tile.x / LandTile.SIZE >> tile.level, tile.z / LandTile.SIZE >> tile.level);
   }

   public long[] picture(int level, int tileX, int tileZ) {
      long[] picture = new long[2 * PART];
      int half = CELLS / 2;
      float[] coarse = this.brightness(level + 1, tileX * half, tileZ * half, half + 1);
      float[] between = new float[(CELLS + 1) * (CELLS + 1)];

      for (int i = 0; i < between.length; i++) {
         int x = i / (CELLS + 1);
         int z = i % (CELLS + 1);
         int nextX = (x + 1) / 2 * (half + 1);
         int nextZ = (z + 1) / 2;
         x = x / 2 * (half + 1);
         z = z / 2;
         between[i] = (coarse[x + z] + coarse[x + nextZ] + coarse[nextX + z] + coarse[nextX + nextZ]) / 4.0F;
      }

      pack(between, picture, 0);
      pack(this.brightness(level, tileX * CELLS, tileZ * CELLS, CELLS + 1), picture, PART);
      return picture;
   }

   private static void pack(float[] values, long[] picture, int from) {
      for (int i = 0; i < CELLS * CELLS; i++) {
         int corner = i / CELLS * (CELLS + 1) + i % CELLS;
         long four = (long)Math.round(values[corner])
            | (long)Math.round(values[corner + 1]) << 8
            | (long)Math.round(values[corner + CELLS + 1]) << 16
            | (long)Math.round(values[corner + CELLS + 2]) << 24;
         picture[from + (i >> 1)] |= four << 32 * (i & 1);
      }
   }

   /** For wide x wide places from this one on, as tiles of this level have it. */
   private float[] brightness(int level, int fromX, int fromZ, int wide) {
      float[] bent = new float[wide * wide];

      for (int scale = 0; scale < SHARES.length; scale++) {
         // In places of this scale. The first one is that of the tile itself.
         int size = 1 << scale;
         int firstX = Math.floorDiv(fromX, size);
         int firstZ = Math.floorDiv(fromZ, size);
         int count = Math.floorDiv(Math.max(fromX - firstX * size, fromZ - firstZ * size) + wide - 1, size) + 2;
         float[] here = new float[count * count];

         for (int i = 0; i < here.length; i++) {
            here[i] = this.bent(level + scale, firstX + i / count, firstZ + i % count);
         }

         for (int i = 0; i < bent.length; i++) {
            float x = (float)(fromX + i / wide - firstX * size) / size;
            float z = (float)(fromZ + i % wide - firstZ * size) / size;
            int at = (int)x * count + (int)z;
            float shareX = x - (int)x;
            float shareZ = z - (int)z;
            float left = here[at] * (1.0F - shareZ) + here[at + 1] * shareZ;
            float right = here[at + count] * (1.0F - shareZ) + here[at + count + 1] * shareZ;
            bent[i] += SHARES[scale] / 3.0F * (left * (1.0F - shareX) + right * shareX);
         }
      }

      for (int i = 0; i < bent.length; i++) {
         bent[i] = bright(bent[i]);
      }

      return bent;
   }

   private static float bright(float bent) {
      float change = bent > 0.0F ? -DARKEST * (1.0F - (float)Math.exp(-SOON * bent)) : BRIGHTEST * (1.0F - (float)Math.exp(SOON * bent));
      return 128.0F + 256.0F * change;
   }

   /** How much the land around a place rises, in blocks for each block away. The same slope on both sides cancels out. Below 0 on ridges. */
   private float bent(int scale, int x, int z) {
      int own = this.height(scale, x, z);
      float sum = 0.0F;

      for (int[] around : LandMesher.AROUND) {
         int next = own == LandTile.NONE ? own : this.height(scale, x + around[0], z + around[1]);
         if (next != LandTile.NONE) {
            float away = (APART << scale) * (around[0] != 0 && around[1] != 0 ? 1.4142135F : 1.0F);
            sum += Math.clamp((next - own) / away, -STEEPEST, STEEPEST);
         }
      }

      return sum / LandMesher.AROUND.length;
   }

   private int height(int scale, int x, int z) {
      int squareX = Math.floorDiv(x, CELLS);
      int squareZ = Math.floorDiv(z, CELLS);
      long key = LandView.key(scale, squareX, squareZ);
      short[] square = this.known.get(key);
      if (square == null) {
         if (this.known.size() >= MOST_KNOWN) {
            this.known.clear();
         }

         int apart = APART << scale;
         square = this.heights.places(squareX * CELLS * apart, squareZ * CELLS * apart, apart);
         this.known.put(key, square);
      }

      return square[Math.floorMod(x, CELLS) * CELLS + Math.floorMod(z, CELLS)];
   }

   /**
    * The picture of a tile of single blocks: before it a byte for each column, see BlockMesher.cornersOfWalls, and before those the last byte of the height that
    * they are for. A house or a huge mushroom above that ground has no such corners, and the shader sees by the height that it lies above.
    */
   static long[] withCorners(long[] picture, IntBinaryOperator corners, IntBinaryOperator heights) {
      int part = LandTile.SIZE * LandTile.SIZE / 8;
      long[] all = new long[2 * part + picture.length];
      System.arraycopy(picture, 0, all, 2 * part, picture.length);

      for (int i = 0; i < LandTile.SIZE * LandTile.SIZE; i++) {
         int x = i / LandTile.SIZE;
         int z = i % LandTile.SIZE;
         all[i >> 3] |= (heights.applyAsInt(x, z) & 255L) << 8 * (i & 7);
         all[part + (i >> 3)] |= (long)corners.applyAsInt(x, z) << 8 * (i & 7);
      }

      return all;
   }

   public interface Heights {
      /** 8 x 8 heights of ground or water, LandTile.NONE where there is nothing. */
      short[] places(int blockX, int blockZ, int apart);
   }
}
