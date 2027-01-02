package dev.uranium.distant;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;

/** Tells from a few chunks whether a folder of explored land belongs to the world they are from. Only reads, and never makes a file or folder. */
public final class LandMatch {
   private static final int SIZE = 32;
   /** As many columns as a chunk has: with fewer in common nobody can tell. */
   private static final int ENOUGH = 256;
   /** Flat worlds and the open sea look the same everywhere. */
   private static final int LEAST_HEIGHTS = 4;
   /** Less than all of it, because players dig and build after a recording. */
   public static final double SURE = 0.8;

   private LandMatch() {
   }

   public record Sample(int chunkX, int chunkZ, Surface surface) {
   }

   /** On the thread that the chunk belongs to. */
   public static Sample read(ChunkAccess chunk, int sea) {
      return new Sample(chunk.getPos().x(), chunk.getPos().z(), SurfaceReader.read(chunk, sea));
   }

   /** folder: of a dimension, with the folders of the levels in it. How much of the ground is exactly the same, from 0 to 1, and 0 if too little of it was ever seen. */
   public static double share(Path folder, RegionStorageInfo info, HolderGetter<Biome> biomes, List<Sample> samples) throws IOException {
      Path finest = folder.resolve("0");
      if (!Files.isDirectory(finest)) {
         return 0.0;
      }

      int known = 0;
      int same = 0;

      try (RegionFileStorage files = new RegionFileStorage(info, finest, false)) {
         for (Sample sample : samples) {
            ChunkPos place = new ChunkPos(Math.floorDiv(sample.chunkX, 2), Math.floorDiv(sample.chunkZ, 2));
            CompoundTag tag = files.read(place);
            Surface square = tag == null ? null : SurfaceFile.read(tag, SIZE, biomes);

            for (int i = 0; square != null && i < 256; i++) {
               int there = square.index((sample.chunkX & 1) * 16 + (i >> 4), (sample.chunkZ & 1) * 16 + (i & 15));
               if (square.isKnown(there) && (square.ground[there] != LandTile.NONE || sample.surface.ground[i] != LandTile.NONE)) {
                  known++;
                  same += square.ground[there] == sample.surface.ground[i] ? 1 : 0;
               }
            }
         }
      }

      return known < ENOUGH ? 0.0 : (double)same / known;
   }

   /** Whether the chunks differ enough from each other to tell one world from another. */
   public static boolean canTell(List<Sample> samples) {
      long heights = samples.stream().flatMapToInt(sample -> java.util.stream.IntStream.range(0, 256).map(i -> sample.surface.ground[i])).filter(y -> y != LandTile.NONE).distinct().count();
      return heights >= LEAST_HEIGHTS;
   }
}
