package dev.uranium.distant;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * What distant land is worked out from. In a world that is played all of it is the level's own. The level of a replay has no seed and no generator that could make the recorded world, so there they are
 * those of the world it was recorded in. What doesn't depend on the seed, such as registries and templates of buildings, always comes from level.
 */
public record LandOrigin(
   ServerLevel level, ResourceKey<Level> dimension, NoiseBasedChunkGenerator generator, RandomState random, ChunkGeneratorStructureState structures, long seed, boolean hasStructures
) {
   public static LandOrigin of(ServerLevel level, NoiseBasedChunkGenerator generator) {
      return new LandOrigin(
         level,
         level.dimension(),
         generator,
         level.getChunkSource().randomState(),
         level.getChunkSource().getGeneratorState(),
         level.getSeed(),
         level.structureManager().shouldGenerateStructures()
      );
   }

   /** Of another world than that of level, made in the same way as the game does it for its own. */
   public static LandOrigin of(ServerLevel level, ResourceKey<Level> dimension, NoiseBasedChunkGenerator generator, long seed, boolean hasStructures) {
      RegistryAccess registries = level.registryAccess();
      RandomState random = RandomState.createForGenerator(registries.lookupOrThrow(Registries.NOISE), seed, generator, level);
      return new LandOrigin(level, dimension, generator, random, generator.createState(registries.lookupOrThrow(Registries.STRUCTURE_SET), random, seed), seed, hasStructures);
   }

   /** Whether this is a replay, and the land that of another world. */
   public boolean isForeign() {
      return this.random != this.level.getChunkSource().randomState();
   }
}
