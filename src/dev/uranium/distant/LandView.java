package dev.uranium.distant;

public record LandView(double cameraX, double cameraZ, double height, int range, int detail) {
   public static final int LEVELS = 21;
   public static final float SIGHT = 100000.0F;
   private static final double LOW = 80.0;
   private static final double FLAT = 32.0;
   private static final double FLATTEST = 128.0;
   private static final double LARGEST = 2.0;

   public static long key(int level, int tileX, int tileZ) {
      return (long)level << 56 | (tileX & 268435455L) << 28 | tileZ & 268435455L;
   }

   public static int level(long key) {
      return (int)(key >>> 56);
   }

   public static int tileX(long key) {
      return (int)(key << 8 >> 36);
   }

   public static int tileZ(long key) {
      return (int)(key << 36 >> 36);
   }

   /** How far away the last of the land can be, this far out and this far above the bottom of the world. */
   public static float farthest(float out, double up) {
      return (float)Math.hypot(out, up);
   }

   public int coarsest() {
      int level = 0;

      while (level < 20 && 32 << level < this.range) {
         level++;
      }

      return level;
   }

   public void visit(LandView.Visitor visitor) {
      int level = this.coarsest();
      int size = 32 << level;
      int fromX = (int)Math.floor((this.cameraX - this.range) / size);
      int toX = (int)Math.floor((this.cameraX + this.range) / size);
      int fromZ = (int)Math.floor((this.cameraZ - this.range) / size);
      int toZ = (int)Math.floor((this.cameraZ + this.range) / size);

      for (int x = fromX; x <= toX; x++) {
         for (int z = fromZ; z <= toZ; z++) {
            this.visit(visitor, level, x, z, true);
         }
      }
   }

   public double distance(int level, int x, int z) {
      double size = 32 << level;
      double awayX = Math.max(0.0, Math.max(x * size - this.cameraX, this.cameraX - (x + 1) * size));
      double awayZ = Math.max(0.0, Math.max(z * size - this.cameraZ, this.cameraZ - (z + 1) * size));
      return Math.sqrt(awayX * awayX + awayZ * awayZ);
   }

   double larger(double distance, double times) {
      double flat = distance / Math.max(this.height, 80.0) / times;
      return 1.0 + 1.0 * Math.clamp((flat - 32.0) / 96.0, 0.0, 1.0);
   }

   public double nearest(int level, double times) {
      double needed = this.detail * times * (1 << level);
      double near = 0.0;
      double far = Math.max(needed, 1.0);

      for (int i = 0; i < 24; i++) {
         double middle = (near + far) / 2.0;
         if (Math.hypot(middle, this.height) * this.larger(middle, times) < needed) {
            near = middle;
         } else {
            far = middle;
         }
      }

      return far;
   }

   /** Whether finer land belongs in the place of this tile, so that it is only there until that comes. */
   public boolean hasParts(LandView.Visitor visitor, long key) {
      return level(key) > 0 && (visitor.keepsParts(key) || this.isCloseEnough(visitor, key));
   }

   /** The same, only from where the camera is. */
   public boolean isCloseEnough(LandView.Visitor visitor, long key) {
      int level = level(key);
      double distance = this.distance(level, tileX(key), tileZ(key));
      double times = visitor.times(key);
      return level > 0 && Math.hypot(distance, visitor.above(key, this.height)) * this.larger(distance, times) * visitor.flatter(key, distance) < this.detail * times * (1 << level);
   }

   /** Whether finer land comes in the place of this tile once somebody looks there. */
   public boolean getsParts(LandView.Visitor visitor, long key) {
      int level = level(key);
      double distance = this.distance(level, tileX(key), tileZ(key));
      double times = Math.max(1.0, visitor.times(key));
      return level > 0 && Math.hypot(distance, visitor.above(key, this.height)) * this.larger(distance, times) * visitor.flatter(key, distance) < this.detail * times * (1 << level);
   }

   /** Whether that can be so. For one that isn't there yet, as nobody knows how high and how flat its land is. */
   public boolean mayGetParts(long key) {
      int level = level(key);
      double distance = this.distance(level, tileX(key), tileZ(key));
      return level > 0 && distance * this.larger(distance, 1.0) < this.detail * (1 << level);
   }

   private void visit(LandView.Visitor visitor, int level, int x, int z, boolean drawn) {
      double distance = this.distance(level, x, z);
      if (!(distance > this.range)) {
         long key = key(level, x, z);
         boolean ready = visitor.isReady(key);
         if (!ready) {
            visitor.missing(key, distance);
         }

         if (this.hasParts(visitor, key)) {
            boolean parts = true;

            for (int i = 0; i < 4; i++) {
               int partX = x * 2 + (i & 1);
               int partZ = z * 2 + (i >> 1);
               parts &= this.distance(level - 1, partX, partZ) > this.range || visitor.isReady(key(level - 1, partX, partZ));
            }

            if (drawn && ready && !parts) {
               visitor.draw(key);
            }

            for (int i = 0; i < 4; i++) {
               this.visit(visitor, level - 1, x * 2 + (i & 1), z * 2 + (i >> 1), drawn && (parts || !ready));
            }
         } else if (drawn && ready) {
            visitor.draw(key);
         }
      }
   }

   public interface Visitor {
      boolean isReady(long var1);

      void draw(long var1);

      void missing(long var1, double var3);

      default double times(long key) {
         return 1.0;
      }

      /** Whether the finer land in the place of this tile stays, although it is far enough away for the wider one. */
      default boolean keepsParts(long key) {
         return false;
      }

      /** How far the camera is above the land of this tile, if that is known better than height. */
      default double above(long key, double height) {
         return height;
      }

      /** How many times larger the columns of this tile may be, because it is flat in the picture. */
      default double flatter(long key, double distance) {
         return 1.0;
      }
   }
}
