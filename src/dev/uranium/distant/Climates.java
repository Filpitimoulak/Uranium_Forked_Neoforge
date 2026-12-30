package dev.uranium.distant;

import java.util.Map;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensitySamplerSet;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * Asks the game itself for the sampler that biomes are picked with, but with far land's own numbers in it. Mods add what they need to a sampler where the
 * game makes it: Fabric API gives it the seed there, and its End doesn't know a biome without that. One made by hand has nothing of it.
 */
final class Climates extends RandomState {
   // Null while the constructor of the game runs.
   private final ThreadLocal<Map<DensityFunction, DensitySampler>> ours = new ThreadLocal<>();

   Climates(RandomState state, NoiseGeneratorSettings settings) {
      super(state.noises, state.seed(), settings.useLegacyRandomSource(), settings.noiseRouter(), state.verticalAnchors());
   }

   Climate.Sampler sampler(SamplerContext context, Map<DensityFunction, DensitySampler> ours) {
      this.ours.set(ours);

      try {
         return this.createClimateSampler(context);
      } finally {
         this.ours.remove();
      }
   }

   @Override
   public DensitySamplerSet samplersWithContext(SamplerContext context) {
      Map<DensityFunction, DensitySampler> ours = this.ours == null ? null : this.ours.get();
      DensitySamplerSet game = super.samplersWithContext(context);
      if (ours == null) {
         return game;
      }

      return function -> {
         DensitySampler sampler = ours.get(function);
         return sampler == null ? game.get(function) : sampler.bind(context);
      };
   }
}
