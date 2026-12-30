package dev.uranium.generation;

import java.util.Arrays;
import net.minecraft.util.Mth;

public final class NoiseColumns {
   private static final ThreadLocal<NoiseColumns> MINE = ThreadLocal.withInitial(NoiseColumns::new);
   private int[] cell = new int[0];
   private float[] into = new float[0];
   private float[] smooth = new float[0];
   private int[] around = new int[0];
   private int[] lower = new int[0];
   private int[] upper = new int[0];
   private float[] low;
   private float[] high;
   private float[] near;
   private float[] far;
   private float[] smoothY;
   private float[] smoothZ;
   private final float[][] corner = new float[8][];
   private float[] nearSide;
   private float[] farSide;
   private float[] slice;

   public static NoiseColumns forThisThread(int heights) {
      NoiseColumns columns = MINE.get();
      if (columns.cell.length < heights) {
         columns.cell = new int[heights];
         columns.into = new float[heights];
         columns.smooth = new float[heights];
         columns.around = new int[heights];
      }

      return columns;
   }

   public void height(int index, int cell, float into, float within) {
      this.cell[index] = cell;
      this.into[index] = within;
      this.smooth[index] = Mth.smoothstep(into);
   }

   public void add(byte[] order, char[] pairs, double[] placesX, double[] placesZ, int sizeY, float amplitude, float[] out) {
      int size = placesZ.length * sizeY;
      this.prepare(placesZ, sizeY, size);

      for (int x = 0; x < placesX.length; x++) {
         int cellX = Mth.floor(placesX[x]);
         float left = (float)(placesX[x] - cellX);
         float right = left - 1.0F;
         lookAround(order, order[cellX & 0xFF], order[cellX + 1 & 0xFF], this.cell, this.around, sizeY);

         for (int z = 0; z < placesZ.length; z++) {
            lookUp(pairs, this.around, Mth.floor(placesZ[z]), sizeY, z * sizeY, this.lower, this.upper);
         }

         contribute(this.lower, 0, left, this.near, this.low, this.corner[0], size);
         contribute(this.lower, 12, right, this.near, this.low, this.corner[1], size);
         contribute(this.upper, 0, left, this.near, this.high, this.corner[2], size);
         contribute(this.upper, 12, right, this.near, this.high, this.corner[3], size);
         contribute(this.lower, 6, left, this.far, this.low, this.corner[4], size);
         contribute(this.lower, 18, right, this.far, this.low, this.corner[5], size);
         contribute(this.upper, 6, left, this.far, this.high, this.corner[6], size);
         contribute(this.upper, 18, right, this.far, this.high, this.corner[7], size);
         float smoothX = Mth.smoothstep(left);
         blend(this.corner[0], this.corner[1], this.corner[2], this.corner[3], smoothX, this.smoothY, this.nearSide, size);
         blend(this.corner[4], this.corner[5], this.corner[6], this.corner[7], smoothX, this.smoothY, this.farSide, size);
         System.arraycopy(out, x * size, this.slice, 0, size);
         addBetween(this.nearSide, this.farSide, this.smoothZ, amplitude, this.slice, size);
         System.arraycopy(this.slice, 0, out, x * size, size);
      }
   }

   private void prepare(double[] placesZ, int sizeY, int size) {
      if (this.lower.length < size) {
         this.lower = new int[size];
         this.upper = new int[size];
         this.low = new float[size];
         this.high = new float[size];
         this.near = new float[size];
         this.far = new float[size];
         this.smoothY = new float[size];
         this.smoothZ = new float[size];

         for (int i = 0; i < 8; i++) {
            this.corner[i] = new float[size];
         }

         this.nearSide = new float[size];
         this.farSide = new float[size];
         this.slice = new float[size];
      }

      for (int z = 0; z < placesZ.length; z++) {
         int from = z * sizeY;
         float into = (float)(placesZ[z] - Mth.floor(placesZ[z]));
         System.arraycopy(this.into, 0, this.low, from, sizeY);
         System.arraycopy(this.smooth, 0, this.smoothY, from, sizeY);
         Arrays.fill(this.near, from, from + sizeY, into);
         Arrays.fill(this.far, from, from + sizeY, into - 1.0F);
         Arrays.fill(this.smoothZ, from, from + sizeY, Mth.smoothstep(into));
      }

      for (int i = 0; i < size; i++) {
         this.high[i] = this.low[i] - 1.0F;
      }
   }

   private static void lookAround(byte[] order, int left, int right, int[] cell, int[] around, int sizeY) {
      if (order.length == 256) {
         for (int y = 0; y < sizeY; y++) {
            int here = cell[y];
            around[y] = order[left + here & 0xFF] & 255
               | (order[left + here + 1 & 0xFF] & 255) << 8
               | (order[right + here & 0xFF] & 255) << 16
               | order[right + here + 1 & 0xFF] << 24;
         }
      }
   }

   private static void lookUp(char[] pairs, int[] around, int cellZ, int sizeY, int at, int[] lower, int[] upper) {
      if (pairs.length == 256) {
         for (int y = 0; y < sizeY; y++) {
            int four = around[y];
            lower[at + y] = pairs[(four & 0xFF) + cellZ & 0xFF] | pairs[(four >> 16 & 0xFF) + cellZ & 0xFF] << '\f';
            upper[at + y] = pairs[(four >> 8 & 0xFF) + cellZ & 0xFF] | pairs[(four >>> 24) + cellZ & 0xFF] << '\f';
         }
      }
   }

   private static void contribute(int[] directions, int shift, float x, float[] z, float[] y, float[] out, int size) {
      int left = 30 - shift;
      int middle = 28 - shift;
      int right = 26 - shift;

      for (int i = 0; i < size; i++) {
         int bits = directions[i];
         out[i] = (bits << left >> 30) * x + (bits << middle >> 30) * z[i] + (bits << right >> 30) * y[i];
      }
   }

   private static void blend(float[] a, float[] b, float[] c, float[] d, float smoothX, float[] smoothY, float[] out, int size) {
      for (int i = 0; i < size; i++) {
         out[i] = NoiseDirections.lerp(smoothY[i], NoiseDirections.lerp(smoothX, a[i], b[i]), NoiseDirections.lerp(smoothX, c[i], d[i]));
      }
   }

   private static void addBetween(float[] near, float[] far, float[] smoothZ, float amplitude, float[] out, int size) {
      for (int i = 0; i < size; i++) {
         out[i] += amplitude * NoiseDirections.lerp(smoothZ[i], near[i], far[i]);
      }
   }
}
