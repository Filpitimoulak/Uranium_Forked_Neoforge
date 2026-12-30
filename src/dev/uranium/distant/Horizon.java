package dev.uranium.distant;

import java.util.Arrays;

public final class Horizon {
   private static final int PARTS = 4096;
   private final double[] slopes = new double[4096];
   private double from;
   private double to;

   public Horizon() {
      this.clear();
   }

   public void clear() {
      Arrays.fill(this.slopes, Double.NEGATIVE_INFINITY);
   }

   public boolean hides(double minX, double minZ, double maxX, double maxZ, double top) {
      if (!this.look(minX, minZ, maxX, maxZ)) {
         return false;
      }

      double slope = top / (top > 0.0 ? near(minX, minZ, maxX, maxZ) : far(minX, minZ, maxX, maxZ));
      int i = (int)Math.floor(this.from);

      for (int last = (int)Math.floor(this.to); i <= last; i++) {
         if (slope >= this.slopes[i & 4095]) {
            return false;
         }
      }

      return true;
   }

   public void add(double minX, double minZ, double maxX, double maxZ, double floor) {
      if (this.look(minX, minZ, maxX, maxZ)) {
         double slope = floor / (floor > 0.0 ? far(minX, minZ, maxX, maxZ) : near(minX, minZ, maxX, maxZ));
         int i = (int)Math.ceil(this.from);

         for (int end = (int)Math.floor(this.to); i < end; i++) {
            this.slopes[i & 4095] = Math.max(this.slopes[i & 4095], slope);
         }
      }
   }

   private boolean look(double minX, double minZ, double maxX, double maxZ) {
      if (minX <= 0.0 && maxX >= 0.0 && minZ <= 0.0 && maxZ >= 0.0) {
         return false;
      }

      double middle = direction(minX + maxX, minZ + maxZ);
      double first = beside(direction(minX, minZ) - middle);
      double second = beside(direction(minX, maxZ) - middle);
      double third = beside(direction(maxX, minZ) - middle);
      double fourth = beside(direction(maxX, maxZ) - middle);
      this.from = (middle + Math.min(Math.min(first, second), Math.min(third, fourth))) * 1024.0;
      this.to = (middle + Math.max(Math.max(first, second), Math.max(third, fourth))) * 1024.0;
      return true;
   }

   private static double direction(double x, double z) {
      double along = x / (Math.abs(x) + Math.abs(z));
      return z >= 0.0 ? 1.0 - along : 3.0 + along;
   }

   private static double beside(double way) {
      return way > 2.0 ? way - 4.0 : (way < -2.0 ? way + 4.0 : way);
   }

   public static double near(double minX, double minZ, double maxX, double maxZ) {
      double x = Math.max(0.0, Math.max(minX, -maxX));
      double z = Math.max(0.0, Math.max(minZ, -maxZ));
      return Math.sqrt(x * x + z * z);
   }

   public static double far(double minX, double minZ, double maxX, double maxZ) {
      double x = Math.max(-minX, maxX);
      double z = Math.max(-minZ, maxZ);
      return Math.sqrt(x * x + z * z);
   }
}
