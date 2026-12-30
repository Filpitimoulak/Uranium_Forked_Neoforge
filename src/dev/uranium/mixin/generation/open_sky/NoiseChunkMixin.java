package dev.uranium.mixin.generation.open_sky;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.generation.sky.OpenSky;
import dev.uranium.generation.sky.WaterLimit;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensitySamplerSet;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NoiseChunk.class)
abstract class NoiseChunkMixin {
   @Shadow
   @Final
   private Aquifer aquifer;
   @Shadow
   @Final
   private SamplerContext samplerContext;
   @Shadow
   @Final
   private DensitySamplerSet cachingSamplers;

   /** The sky is asked first: each of the game's caches keeps one volume, and what comes later may read the lower part from there. */
   @WrapOperation(
      method = "<init>",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/level/levelgen/densityfunction/DensitySampler$Bound;sampleVolume(Lnet/minecraft/world/level/levelgen/densityfunction/DensityVolume;)Lnet/minecraft/world/level/levelgen/densityfunction/ScopedDensityBuffer;"
      )
   )
   private ScopedDensityBuffer uranium$leaveOutSky(
      DensitySampler.Bound sampler, DensityVolume volume, Operation<ScopedDensityBuffer> game, @Local(argsOnly = true) DensityFunction finalDensity
   ) {
      OpenSky sky = this.aquifer instanceof WaterLimit ? OpenSky.of(finalDensity) : null;
      DensityVolume below = sky == null
         ? null
         : sky.below(volume, this.samplerContext, this.cachingSamplers, ((WaterLimit)this.aquifer).uranium$onlySolidAbove());
      if (below == null) {
         return game.call(sampler, volume);
      }

      try (ScopedDensityBuffer lower = game.call(sampler, below)) {
         ScopedDensityBuffer all = this.samplerContext.acquireBuffer(volume);
         OpenSky.fill(all.asArrayUnsafe(), volume, lower.asArrayUnsafe(), below);
         return all;
      }
   }
}
