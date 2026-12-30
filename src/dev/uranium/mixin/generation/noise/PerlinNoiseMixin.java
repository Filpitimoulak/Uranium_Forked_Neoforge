package dev.uranium.mixin.generation.noise;

import dev.uranium.generation.ColumnNoise;
import dev.uranium.generation.NoiseColumns;
import dev.uranium.generation.NoiseDirections;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.synth.GradientNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PerlinNoise.class)
abstract class PerlinNoiseMixin extends GradientNoise implements ColumnNoise {
   @Unique
   private char[] uranium$pairs;

   private PerlinNoiseMixin(RandomSource random) {
      super(random);
   }

   @Inject(method = "<init>", at = @At("TAIL"))
   private void uranium$makePairs(RandomSource random, CallbackInfo ci) {
      this.uranium$pairs = NoiseDirections.pairs(this.perms);
   }

   @Inject(method = "addToVolume", at = @At("HEAD"), cancellable = true)
   private void uranium$addColumns(DensityBuffer buffer, DensityVolume volume, double xzScale, double yScale, float amplitude, CallbackInfo ci) {
      if (volume.sizeZ() * volume.sizeY() >= 16) {
         NoiseColumns columns = NoiseColumns.forThisThread(volume.sizeY());

         for (int i = 0; i < volume.sizeY(); i++) {
            double y = wrap(volume.blockY(i) * yScale) + this.offsetY;
            int cell = Mth.floor(y);
            float into = (float)(y - cell);
            columns.height(i, cell, into, into);
         }

         this.uranium$add(columns, buffer, volume, xzScale, amplitude);
         ci.cancel();
      }
   }

   @Override
   public void uranium$add(NoiseColumns columns, DensityBuffer buffer, DensityVolume volume, double xzScale, float amplitude) {
      double[] x = new double[volume.sizeX()];

      for (int i = 0; i < x.length; i++) {
         x[i] = wrap(volume.blockX(i) * xzScale) + this.offsetX;
      }

      double[] z = new double[volume.sizeZ()];

      for (int i = 0; i < z.length; i++) {
         z[i] = wrap(volume.blockZ(i) * xzScale) + this.offsetZ;
      }

      columns.add(this.perms, this.uranium$pairs, x, z, volume.sizeY(), amplitude, buffer.asArrayUnsafe());
   }

   @Overwrite
   protected float sampleAndLerp(int x, int y, int z, float relativeX, float relativeY, float relativeZ, float originalRelativeY) {
      return NoiseDirections.sample(
         this.perms,
         this.uranium$pairs,
         x,
         y,
         z,
         relativeX,
         relativeY,
         relativeZ,
         Mth.smoothstep(relativeX),
         Mth.smoothstep(originalRelativeY),
         Mth.smoothstep(relativeZ)
      );
   }
}
