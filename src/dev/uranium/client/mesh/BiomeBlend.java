package dev.uranium.client.mesh;

import java.util.Arrays;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSpecialEffects.GrassColorModifier;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.SingleValuePalette;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;

public final class BiomeBlend {
   private static final ThreadLocal<BiomeBlend> PER_THREAD = ThreadLocal.withInitial(BiomeBlend::new);
   private static final int SIZE = 16;
   private int @Nullable [] wanted;
   private int @Nullable [] filled;
   private int[] colors = new int[0];
   private long[] rows = new long[0];
   private final long[] columns = new long[16];
   private @Nullable Biome knownBiome;
   private int knownColor;

   private BiomeBlend() {
   }

   public static void want(int @Nullable [] layer) {
      PER_THREAD.get().wanted = layer;
   }

   public static int @Nullable [] fillWanted(LevelReader level, BlockPos pos, int radius, ColorResolver resolver) {
      BiomeBlend blend = PER_THREAD.get();
      int[] layer = blend.wanted;
      blend.wanted = null;
      if (layer != null && radius >= 1 && radius <= 16) {
         if (layer != blend.filled) {
            blend.fill(layer, level, pos.getX(), pos.getY(), pos.getZ(), radius, resolver);
            blend.filled = layer;
         }

         return layer;
      } else {
         return null;
      }
   }

   static void fill(int[] layer, LevelReader level, BlockPos pos, int radius, ColorResolver resolver) {
      PER_THREAD.get().fill(layer, level, pos.getX(), pos.getY(), pos.getZ(), radius, resolver);
   }

   private void fill(int[] layer, LevelReader level, int x, int y, int z, int radius, ColorResolver resolver) {
      int minX = (x & -16) - radius;
      int minZ = (z & -16) - radius;
      int span = 16 + 2 * radius;
      Biome only = onlyBiome(level, minX, y, minZ, span);
      if (only != null && sameEverywhere(resolver, only)) {
         Arrays.fill(layer, ARGB.opaque(resolver.getColor(only, x, z)));
      } else {
         if (this.colors.length < span * span) {
            this.colors = new int[span * span];
            this.rows = new long[span * 16];
         }

         this.readColors(level, minX, y, minZ, span, resolver);
         this.average(layer, span, 2 * radius + 1);
      }
   }

   private static boolean sameEverywhere(ColorResolver resolver, Biome biome) {
      return resolver == BiomeColors.GRASS_COLOR_RESOLVER
         ? biome.getSpecialEffects().grassColorModifier() == GrassColorModifier.NONE
         : resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER || resolver == BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER || resolver == BiomeColors.WATER_COLOR_RESOLVER;
   }

   private static @Nullable Biome onlyBiome(LevelReader level, int minX, int y, int minZ, int span) {
      Biome only = null;

      for (int chunkZ = minZ >> 4; chunkZ <= minZ + span - 1 >> 4; chunkZ++) {
         for (int chunkX = minX >> 4; chunkX <= minX + span - 1 >> 4; chunkX++) {
            Biome biome = onlyBiome(biomesIn(level, chunkX, y, chunkZ));
            if (biome == null || only != null && only != biome) {
               return null;
            }

            only = biome;
         }
      }

      return only;
   }

   private static @Nullable Biome onlyBiome(@Nullable PalettedContainer<Holder<Biome>> biomes) {
      return biomes != null && biomes.data.palette() instanceof SingleValuePalette<Holder<Biome>> palette ? palette.valueFor(0).value() : null;
   }

   private static @Nullable PalettedContainer<Holder<Biome>> biomesIn(LevelReader level, int chunkX, int y, int chunkZ) {
      ChunkAccess chunk = level.getChunk(chunkX, chunkZ, ChunkStatus.BIOMES, false);
      if (chunk != null && (chunk.getClass() == LevelChunk.class || chunk.getClass() == ProtoChunk.class)) {
         return chunk.getSection(chunk.getSectionIndex(clampY(chunk, y))).getBiomes() instanceof PalettedContainer<Holder<Biome>> biomes ? biomes : null;
      } else {
         return null;
      }
   }

   private static int clampY(LevelReader level, int y) {
      return Math.clamp(y, level.getMinY(), level.getMaxY());
   }

   private static int clampY(ChunkAccess chunk, int y) {
      return Math.clamp(y, chunk.getMinY(), chunk.getMaxY());
   }

   private void readColors(LevelReader level, int minX, int y, int minZ, int span, ColorResolver resolver) {
      this.knownBiome = null;
      int maxX = minX + span - 1;
      int maxZ = minZ + span - 1;
      int inSectionY = clampY(level, y) & 15;

      for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++) {
         int fromZ = Math.max(minZ, SectionPos.sectionToBlockCoord(chunkZ));
         int toZ = Math.min(maxZ, SectionPos.sectionToBlockCoord(chunkZ, 15));

         for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++) {
            int fromX = Math.max(minX, SectionPos.sectionToBlockCoord(chunkX));
            int toX = Math.min(maxX, SectionPos.sectionToBlockCoord(chunkX, 15));
            PalettedContainer<Holder<Biome>> biomes = biomesIn(level, chunkX, y, chunkZ);
            Biome only = onlyBiome(biomes);

            for (int z = fromZ; z <= toZ; z++) {
               int cell = (z - minZ) * span - minX;

               for (int x = fromX; x <= toX; x++) {
                  Biome biome = only != null ? only : (biomes != null ? biomes.get(x & 15, inSectionY, z & 15) : level.getBiome(x, y, z)).value();
                  this.colors[cell + x] = this.colorOf(resolver, biome, x, z);
               }
            }
         }
      }

      this.knownBiome = null;
   }

   private int colorOf(ColorResolver resolver, Biome biome, int x, int z) {
      if (biome == this.knownBiome) {
         return this.knownColor;
      }

      int color = resolver.getColor(biome, x, z);
      if (sameEverywhere(resolver, biome)) {
         this.knownBiome = biome;
         this.knownColor = color;
      }

      return color;
   }

   private void average(int[] layer, int span, int window) {
      int[] colors = this.colors;
      long[] rows = this.rows;

      for (int z = 0; z < span; z++) {
         int from = z * span;
         long sum = 0L;

         for (int i = 0; i < window - 1; i++) {
            sum += spread(colors[from + i]);
         }

         for (int x = 0; x < 16; x++) {
            sum += spread(colors[from + x + window - 1]);
            rows[z * 16 + x] = sum;
            sum -= spread(colors[from + x]);
         }
      }

      long[] columns = this.columns;
      Arrays.fill(columns, 0L);

      for (int cell = 0; cell < (window - 1) * 16; cell++) {
         columns[cell & 15] = columns[cell & 15] + rows[cell];
      }

      int count = window * window;
      long lastSum = -1L;
      int lastColor = 0;

      for (int cell = 0; cell < 256; cell++) {
         long sum = columns[cell & 15] + rows[cell + (window - 1) * 16];
         columns[cell & 15] = sum - rows[cell];
         if (sum != lastSum) {
            lastSum = sum;
            lastColor = ARGB.color((int)(sum >>> 40) / count, (int)(sum >>> 20 & 1048575L) / count, (int)(sum & 1048575L) / count);
         }

         layer[cell] = lastColor;
      }
   }

   private static long spread(int color) {
      return (long)(color & 0xFF0000) << 24 | (long)(color & 0xFF00) << 12 | color & 0xFF;
   }
}
