package dev.uranium.generation.biome;

import java.util.Arrays;
import net.minecraft.core.Holder;
import net.minecraft.util.BitStorage;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.PalettedContainer;

public final class BiomeBorders {
   private static final int SIZE = 6;
   private static final int CORNERS = 8;
   private final Holder<Biome>[] biomes;
   private final double[] offsets;
   private final boolean[] known;
   private final int height;
   private final int minX;
   private final int minY;
   private final int minZ;
   private final long seed;
   private final int[] points = new int[8];
   private final double[] squaresX = new double[32];
   private final double[] squaresY = new double[32];
   private final double[] squaresZ = new double[32];
   private final double[] sums = new double[8];
   private final byte[] closest = new byte[64];
   private final int[] ids = new int[8];

   public BiomeBorders(Holder<Biome>[] biomes, double[] offsets, int height, int minX, int minY, int minZ, long seed) {
      this.biomes = biomes;
      this.offsets = offsets;
      this.known = new boolean[biomes.length];
      this.height = height;
      this.minX = minX;
      this.minY = minY;
      this.minZ = minZ;
      this.seed = seed;
   }

   public void prepare(int point) {
      if (!this.known[point]) {
         this.known[point] = true;
         int y = point % this.height;
         int column = point / this.height;
         long random = BiomeManager.prepareFiddleSeed(this.seed, this.minX + column / 6, this.minY + y, this.minZ + column % 6);
         this.offsets[point * 3] = BiomeManager.getFiddle(random);
         random = BiomeManager.nextFiddleSeed(this.seed, random);
         this.offsets[point * 3 + 1] = BiomeManager.getFiddle(random);
         random = BiomeManager.nextFiddleSeed(this.seed, random);
         this.offsets[point * 3 + 2] = BiomeManager.getFiddle(random);
      }
   }

   public void fill(PalettedContainer<Holder<Biome>> section, int below) {
      for (int x = 0; x < 5; x++) {
         for (int z = 0; z < 5; z++) {
            for (int y = 0; y < 5; y++) {
               this.fillCell(section, below, x, y, z);
            }
         }
      }
   }

   private void fillCell(PalettedContainer<Holder<Biome>> section, int below, int x, int y, int z) {
      int[] points = this.points;
      int first = (x * 6 + z) * this.height + below + y;
      Holder<Biome> biome = this.biomes[first];
      boolean same = true;

      for (int corner = 0; corner < 8; corner++) {
         int point = first + (corner >> 2) * 6 * this.height + (corner & 1) * this.height + (corner >> 1 & 1);
         points[corner] = point;
         Holder<Biome> other = this.biomes[point];
         same &= other == biome || other.equals(biome);
      }

      int fromX = start(x);
      int fromY = start(y);
      int fromZ = start(z);
      int toX = end(x);
      int toY = end(y);
      int toZ = end(z);
      if (same) {
         int id = section.data.palette().idFor(biome, section);
         if (id != 0) {
            BitStorage storage = section.data.storage();

            for (int blockY = fromY; blockY < toY; blockY++) {
               for (int blockZ = fromZ; blockZ < toZ; blockZ++) {
                  for (int blockX = fromX; blockX < toX; blockX++) {
                     storage.set(blockY << 8 | blockZ << 4 | blockX, id);
                  }
               }
            }
         }
      } else {
         this.findClosest(fromX, fromY, fromZ, toX, toY, toZ);
         int[] ids = this.ids;
         Arrays.fill(ids, -1);

         for (int blockX = fromX; blockX < toX; blockX++) {
            for (int blockZ = fromZ; blockZ < toZ; blockZ++) {
               for (int blockY = fromY; blockY < toY; blockY++) {
                  int corner = this.closest[((blockX + 2 & 3) << 2 | blockZ + 2 & 3) << 2 | blockY + 2 & 3];
                  int id = ids[corner];
                  if (id < 0) {
                     id = section.data.palette().idFor(this.biomes[points[corner]], section);
                     ids[corner] = id;
                  }

                  if (id != 0) {
                     section.data.storage().set(blockY << 8 | blockZ << 4 | blockX, id);
                  }
               }
            }
         }
      }
   }

   private static int start(int cell) {
      return Math.max(cell * 4 - 2, 0);
   }

   private static int end(int cell) {
      return Math.min(cell * 4 + 2, 16);
   }

   private void findClosest(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
      double[] squaresX = this.squaresX;
      double[] squaresY = this.squaresY;
      double[] squaresZ = this.squaresZ;

      for (int corner = 0; corner < 8; corner++) {
         int point = this.points[corner];
         this.prepare(point);
         double offsetX = this.offsets[point * 3];
         double offsetY = this.offsets[point * 3 + 1];
         double offsetZ = this.offsets[point * 3 + 2];

         for (int i = 0; i < 4; i++) {
            double near = i / 4.0;
            double far = near - 1.0;
            double x = ((corner & 4) == 0 ? near : far) + offsetX;
            double y = ((corner & 2) == 0 ? near : far) + offsetY;
            double z = ((corner & 1) == 0 ? near : far) + offsetZ;
            squaresX[i * 8 + corner] = x * x;
            squaresY[i * 8 + corner] = y * y;
            squaresZ[i * 8 + corner] = z * z;
         }
      }

      double[] sums = this.sums;
      byte[] closest = this.closest;

      for (int blockX = fromX; blockX < toX; blockX++) {
         int x = blockX + 2 & 3;

         for (int blockY = fromY; blockY < toY; blockY++) {
            int y = blockY + 2 & 3;

            for (int corner = 0; corner < 8; corner++) {
               sums[corner] = squaresX[x * 8 + corner] + squaresY[y * 8 + corner];
            }

            for (int blockZ = fromZ; blockZ < toZ; blockZ++) {
               int z = blockZ + 2 & 3;
               double least = sums[0] + squaresZ[z * 8];
               int winner = 0;

               for (int corner = 1; corner < 8; corner++) {
                  double distance = sums[corner] + squaresZ[z * 8 + corner];
                  if (least > distance) {
                     least = distance;
                     winner = corner;
                  }
               }

               closest[(x << 2 | z) << 2 | y] = (byte)winner;
            }
         }
      }
   }
}
