package dev.uranium.distant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.VerticalAnchor.Context;
import net.minecraft.world.level.levelgen.carver.CanyonWorldCarver;
import net.minecraft.world.level.levelgen.carver.CaveWorldCarver;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.minecraft.world.level.levelgen.carver.CanyonWorldCarver.Shape;

final class LandCaves {
   private static final int RANGE = 8;
   private static final int GROUP = 8;
   private static final int REMEMBERED = 2048;
   private static final int HIDDEN = 24;
   private static final int NUMBERS = 5;
   private final LandCaves.Carvers carvers;
   private final long seed;
   private final Context heights;
   private final int lowest;
   /** So many areas of 128 x 128 blocks are kept, and as many from before. One takes some 20 KB. With far fewer each is worked out again and again. */
   private static final int MOST_GROUPS = Math.max(16, Integer.getInteger("uranium.distant.cave_groups", 2048));
   /** For tests: how many areas were worked out, and how long that took. */
   static final LongAdder TIMES = new LongAdder();
   static final LongAdder NANOS = new LongAdder();
   private static final long CALM_MILLIS = Long.getLong("uranium.distant.caves_calm", 10000L);
   /** Tiles in this time, when that is as good as nothing. */
   private static final int FEW = 100;
   private final AtomicInteger dug = new AtomicInteger();
   private long looked;
   private volatile Map<Long, List<LandCaves.Tunnel>> groups = new ConcurrentHashMap<>();
   private volatile Map<Long, List<LandCaves.Tunnel>> older = Map.of();

   LandCaves(LandCaves.Carvers carvers, long seed, Context heights, int sea) {
      this.carvers = carvers;
      this.seed = seed;
      this.heights = heights;
      this.lowest = sea - 24;
   }

   /**
    * Asked in every frame. When the land is finished most of them only lie there, up to 88 MB. A few pieces close to the player are still made again now and
    * then, because real blocks change. So what nobody needed in two of these times is gone, and only while next to nothing is made.
    */
   void calm(long now) {
      if (now - this.looked > CALM_MILLIS) {
         this.looked = now;
         int count = this.dug.getAndSet(0);
         if (count < FEW && !(this.groups.isEmpty() && this.older.isEmpty())) {
            synchronized (this) {
               this.older = this.groups;
               this.groups = new ConcurrentHashMap<>();
            }
         }
      }
   }

   void dig(LandBlocks blocks, LandTile tile) {
      this.dug.incrementAndGet();
      int around = blocks.margin * tile.step;
      int fromX = tile.x - around;
      int fromZ = tile.z - around;
      int size = blocks.wide * tile.step;
      int group = 128;
      int reach = 128;

      for (int x = Math.floorDiv(fromX - reach, group); x <= Math.floorDiv(fromX + size + reach, group); x++) {
         for (int z = Math.floorDiv(fromZ - reach, group); z <= Math.floorDiv(fromZ + size + reach, group); z++) {
            for (LandCaves.Tunnel tunnel : this.group(x, z)) {
               float startX = fromX - x * group;
               float startZ = fromZ - z * group;
               if (tunnel.minX < startX + size && tunnel.maxX > startX && tunnel.minZ < startZ + size && tunnel.maxZ > startZ) {
                  this.dig(blocks, tile.step, tunnel, startX, startZ);
               }
            }
         }
      }
   }

   private void dig(LandBlocks blocks, int step, LandCaves.Tunnel tunnel, float startX, float startZ) {
      float[] all = tunnel.hollows;
      int size = blocks.wide * step;

      for (int i = 0; i < all.length; i += 5) {
         float x = all[i] - startX - 0.5F;
         float z = all[i + 2] - startZ - 0.5F;
         float wide = all[i + 3];
         if (!(x + wide < 0.0F) && !(z + wide < 0.0F) && !(x - wide > size) && !(z - wide > size)) {
            float y = all[i + 1] + 0.5F;
            float tall = all[i + 4];

            for (int column = Math.max(0, Mth.ceil((x - wide) / step)); column < blocks.wide && column * step < x + wide; column++) {
               float awayX = (column * step - x) / wide;

               for (int row = Math.max(0, Mth.ceil((z - wide) / step)); row < blocks.wide && row * step < z + wide; row++) {
                  float awayZ = (row * step - z) / wide;
                  float away = awayX * awayX + awayZ * awayZ;
                  if (!(away >= 1.0F)) {
                     int here = column * blocks.wide + row;
                     if (tunnel.widths == null) {
                        float up = Mth.sqrt(1.0F - away);
                        int top = Mth.ceil(y + tall * up) - 1;
                        int bottom = Mth.floor(y + tall * Math.max(tunnel.floor, -up)) + 1;
                        blocks.fill(blocks.solid, here, bottom, top, false);
                     } else {
                        int top = Mth.ceil(y + tall * Mth.sqrt(6.0F * (1.0F - away)));

                        for (int height = Math.max(Mth.floor(y - tall) - 1, blocks.minY) + 1; height <= Math.min(top, Mth.floor(y - 0.5F + tall) + 1); height++) {
                           float awayY = (height - y) / tall;
                           int width = height - blocks.minY - 1;
                           if (width >= 0 && width < tunnel.widths.length && away * tunnel.widths[width] + awayY * awayY / 6.0F < 1.0F) {
                              blocks.clear(blocks.solid, here, height);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private List<LandCaves.Tunnel> group(int groupX, int groupZ) {
      if (this.groups.size() >= MOST_GROUPS) {
         this.forget();
      }

      return this.groups.computeIfAbsent((long)groupX << 32 | groupZ & 4294967295L, any -> {
         List<LandCaves.Tunnel> known = this.older.get(any);
         if (known != null) {
            return known;
         }

         long start = System.nanoTime();
         List<LandCaves.Tunnel> tunnels = new ArrayList<>();
         WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));

         for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
               int chunkX = groupX * 8 + x;
               int chunkZ = groupZ * 8 + z;
               int index = 0;

               for (WorldCarver carver : this.carvers.at(chunkX, chunkZ)) {
                  random.setLargeFeatureSeed(this.seed + index++, chunkX, chunkZ);
                  if (carver.isStartChunk(random)) {
                     this.follow(carver, random, x * 16, z * 16, tunnels);
                  }
               }
            }
         }

         TIMES.increment();
         NANOS.add(System.nanoTime() - start);
         return tunnels.isEmpty() ? List.of() : tunnels;
      });
   }

   /** Groups that nobody asked for since the last time are gone, the others move over one by one. */
   private synchronized void forget() {
      if (this.groups.size() >= MOST_GROUPS) {
         this.older = this.groups;
         this.groups = new ConcurrentHashMap<>();
      }
   }

   private void follow(WorldCarver carver, RandomSource random, int x, int z, List<LandCaves.Tunnel> tunnels) {
      int longest = (carver.getRange() * 2 - 1) * 16;
      if (carver instanceof CaveWorldCarver cave) {
         this.cave(cave, random, x, z, longest, tunnels);
      } else if (carver instanceof CanyonWorldCarver canyon) {
         this.canyon(canyon, random, x, z, longest, tunnels);
      }
   }

   private void cave(CaveWorldCarver cave, RandomSource random, int chunkX, int chunkZ, int longest, List<LandCaves.Tunnel> tunnels) {
      int count = cave.count().sample(random);

      for (int i = 0; i < count; i++) {
         double x = chunkX + random.nextInt(16);
         double y = cave.y().sample(random, this.heights);
         double z = chunkZ + random.nextInt(16);
         double wide = cave.horizontalRadiusMultiplier().sample(random);
         double tall = cave.verticalRadiusMultiplier().sample(random);
         double start = cave.startVerticalRadiusMultiplier().sample(random);
         float floor = cave.floorLevel().sample(random);
         LandCaves.Digger digger = new LandCaves.Digger(this.lowest);
         int branches = 1;
         if (random.nextInt(4) == 0) {
            double flat = cave.roomVerticalRadiusMultiplier().sample(random);
            double radius = 1.5 + (1.0F + random.nextFloat() * 6.0F);
            digger.dig(x + 1.0, y, z, radius, radius * flat);
            branches += random.nextInt(4);
         }

         for (int branch = 0; branch < branches; branch++) {
            float direction = random.nextFloat() * (float) (Math.PI * 2);
            float slope = (random.nextFloat() - 0.5F) / 4.0F;
            float thick = cave.thickness().sample(random);
            if (cave.weirdThicknessBias() && random.nextInt(10) == 0) {
               thick *= random.nextFloat() * random.nextFloat() * 3.0F + 1.0F;
            }

            int steps = longest - random.nextInt(longest / 4);
            tunnel(digger, random.nextLong(), x, y, z, wide, tall, thick, direction, slope, 0, steps, start);
         }

         digger.finish(tunnels, floor, null);
      }
   }

   private static void tunnel(
      LandCaves.Digger digger,
      long seed,
      double x,
      double y,
      double z,
      double wide,
      double tall,
      float thick,
      float direction,
      float slope,
      int from,
      int steps,
      double flat
   ) {
      RandomSource random = RandomSource.createThreadLocalInstance(seed);
      int fork = random.nextInt(steps / 2) + steps / 4;
      float straight = random.nextInt(6) == 0 ? 0.92F : 0.7F;
      float turn = 0.0F;
      float bend = 0.0F;

      for (int step = from; step < steps; step++) {
         double radius = 1.5 + Mth.sin((float) Math.PI * step / steps) * thick;
         float along = Mth.cos(slope);
         x += Mth.cos(direction) * along;
         y += Mth.sin(slope);
         z += Mth.sin(direction) * along;
         slope = slope * straight + bend * 0.1F;
         direction += turn * 0.1F;
         bend = bend * 0.9F + (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 2.0F;
         turn = turn * 0.75F + (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 4.0F;
         if (step == fork && thick > 1.0F) {
            tunnel(
               digger,
               random.nextLong(),
               x,
               y,
               z,
               wide,
               tall,
               random.nextFloat() * 0.5F + 0.5F,
               direction - (float) (Math.PI / 2),
               slope / 3.0F,
               step,
               steps,
               1.0
            );
            tunnel(
               digger,
               random.nextLong(),
               x,
               y,
               z,
               wide,
               tall,
               random.nextFloat() * 0.5F + 0.5F,
               direction + (float) (Math.PI / 2),
               slope / 3.0F,
               step,
               steps,
               1.0
            );
            return;
         }

         if (random.nextInt(4) != 0) {
            digger.dig(x, y, z, radius * wide, radius * flat * tall);
         }
      }
   }

   private void canyon(CanyonWorldCarver canyon, RandomSource random, int chunkX, int chunkZ, int longest, List<LandCaves.Tunnel> tunnels) {
      double x = chunkX + random.nextInt(16);
      int y = canyon.y().sample(random, this.heights);
      double z = chunkZ + random.nextInt(16);
      float direction = random.nextFloat() * (float) (Math.PI * 2);
      float slope = canyon.verticalRotation().sample(random);
      double flat = canyon.shape().yScale().sample(random);
      float thick = canyon.shape().thickness().sample(random);
      int steps = (int)(longest * canyon.shape().distanceFactor().sample(random));
      Shape shape = canyon.shape();
      RandomSource own = RandomSource.createThreadLocalInstance(random.nextLong());
      float[] widths = new float[this.heights.height()];
      float width = 1.0F;

      for (int i = 0; i < widths.length; i++) {
         if (i == 0 || own.nextInt(shape.widthSmoothness()) == 0) {
            width = 1.0F + own.nextFloat() * own.nextFloat();
         }

         widths[i] = width * width;
      }

      LandCaves.Digger digger = new LandCaves.Digger(this.lowest);
      float turn = 0.0F;
      float bend = 0.0F;
      double height = y;

      for (int step = 0; step < steps; step++) {
         double radius = 1.5 + Mth.sin(step * (float) Math.PI / steps) * thick;
         double wide = radius * shape.horizontalRadiusFactor().sample(own);
         float middle = 1.0F - Math.abs(0.5F - (float)step / steps) * 2.0F;
         double tall = (shape.verticalRadiusDefaultFactor() + shape.verticalRadiusCenterFactor() * middle)
            * (radius * flat)
            * Mth.randomBetween(own, 0.75F, 1.0F);
         float along = Mth.cos(slope);
         x += Mth.cos(direction) * along;
         height += Mth.sin(slope);
         z += Mth.sin(direction) * along;
         slope = slope * 0.7F + bend * 0.05F;
         direction += turn * 0.05F;
         bend = bend * 0.8F + (own.nextFloat() - own.nextFloat()) * own.nextFloat() * 2.0F;
         turn = turn * 0.5F + (own.nextFloat() - own.nextFloat()) * own.nextFloat() * 4.0F;
         if (own.nextInt(4) != 0) {
            digger.dig(x, height, z, wide, tall);
         }
      }

      digger.finish(tunnels, 0.0F, widths);
   }

   interface Carvers {
      List<WorldCarver> at(int var1, int var2);
   }

   private static final class Digger {
      private final int lowest;
      private float[] hollows = new float[640];
      private int count;
      private float minX = Float.MAX_VALUE;
      private float minZ = Float.MAX_VALUE;
      private float maxX = -Float.MAX_VALUE;
      private float maxZ = -Float.MAX_VALUE;

      Digger(int lowest) {
         this.lowest = lowest;
      }

      void dig(double x, double y, double z, double wide, double tall) {
         if (!(y + tall < this.lowest)) {
            if (this.count == this.hollows.length) {
               this.hollows = Arrays.copyOf(this.hollows, this.count * 2);
            }

            this.hollows[this.count++] = (float)x;
            this.hollows[this.count++] = (float)y;
            this.hollows[this.count++] = (float)z;
            this.hollows[this.count++] = (float)wide;
            this.hollows[this.count++] = (float)tall;
            this.minX = (float)Math.min(this.minX, x - wide);
            this.minZ = (float)Math.min(this.minZ, z - wide);
            this.maxX = (float)Math.max(this.maxX, x + wide);
            this.maxZ = (float)Math.max(this.maxZ, z + wide);
         }
      }

      void finish(List<LandCaves.Tunnel> tunnels, float floor, float[] widths) {
         if (this.count > 0) {
            tunnels.add(new LandCaves.Tunnel(Arrays.copyOf(this.hollows, this.count), floor, widths, this.minX, this.minZ, this.maxX, this.maxZ));
         }
      }
   }

   private record Tunnel(float[] hollows, float floor, float[] widths, float minX, float minZ, float maxX, float maxZ) {
   }
}
