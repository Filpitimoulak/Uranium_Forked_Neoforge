package dev.uranium.client.world;

import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.SingleValuePalette;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Whether all 216 places around the camera, where the game asks for the biome in every tick, lie in the same one. */
public final class OneBiome {
   /** GaussianSampler: from 2 places before the camera's to 3 behind it. A place is 4 blocks wide. */
   private static final int BEFORE = 2, BEHIND = 3;

   private OneBiome() {
   }

   /** The only biome's colors and sounds, or null: there are several, or it isn't known without asking for each place. */
   public static @Nullable EnvironmentAttributeMap around(Level level, Vec3 position) {
      // The same steps as in SpatialAttributeInterpolator and GaussianSampler, so that they round alike.
      int x = Mth.floor(position.x() * 0.25 - 0.5);
      int y = Mth.floor(position.y() * 0.25 - 0.5);
      int z = Mth.floor(position.z() * 0.25 - 0.5);
      EnvironmentAttributeMap only = null;

      for (int chunkZ = z - BEFORE >> 2; chunkZ <= z + BEHIND >> 2; chunkZ++) {
         for (int chunkX = x - BEFORE >> 2; chunkX <= x + BEHIND >> 2; chunkX++) {
            ChunkAccess chunk = level.getChunk(chunkX, chunkZ, ChunkStatus.BIOMES, false);
            if (chunk == null || chunk.getClass() != LevelChunk.class) {
               return null;
            }

            LevelChunkSection[] sections = chunk.getSections();
            int first = section(chunk, y - BEFORE);
            int last = section(chunk, y + BEHIND);

            for (int i = first; i <= last; i++) {
               EnvironmentAttributeMap here = only(sections[i]);
               if (here == null || only != null && here != only) {
                  return null;
               }

               only = here;
            }
         }
      }

      return only;
   }

   /** Above and below the world the game takes the last section. */
   private static int section(ChunkAccess chunk, int place) {
      return chunk.getSectionIndex(Math.clamp((place << 2) + 2, chunk.getMinY(), chunk.getMaxY()));
   }

   private static @Nullable EnvironmentAttributeMap only(LevelChunkSection section) {
      return section.getBiomes() instanceof PalettedContainer<Holder<Biome>> biomes && biomes.data.palette() instanceof SingleValuePalette<Holder<Biome>> palette
         ? palette.valueFor(0).value().getAttributes()
         : null;
   }
}
