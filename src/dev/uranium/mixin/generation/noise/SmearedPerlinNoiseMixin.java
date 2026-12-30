package dev.uranium.mixin.generation.noise;

import dev.uranium.generation.ColumnNoise;
import dev.uranium.generation.NoiseColumns;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import net.minecraft.world.level.levelgen.synth.SmearedPerlinNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SmearedPerlinNoise.class)
abstract class SmearedPerlinNoiseMixin extends PerlinNoise {
   private SmearedPerlinNoiseMixin(RandomSource random) {
      super(random);
   }

   @Shadow
   private double computeFudgeY(double originalY, double relativeY) {
      throw new AssertionError();
   }

   @Inject(method = "addToVolume", at = @At("HEAD"), cancellable = true)
   private void uranium$addColumns(DensityBuffer buffer, DensityVolume volume, double xzScale, double yScale, float amplitude, CallbackInfo ci) {
      if (volume.sizeZ() * volume.sizeY() >= 16) {
         NoiseColumns columns = NoiseColumns.forThisThread(volume.sizeY());

         for (int i = 0; i < volume.sizeY(); i++) {
            double place = volume.blockY(i) * yScale;
            double y = wrap(place) + this.offsetY;
            int cell = Mth.floor(y);
            double into = y - cell;
            columns.height(i, cell, (float)into, (float)(into - this.computeFudgeY(place, into)));
         }

         ((ColumnNoise)this).uranium$add(columns, buffer, volume, xzScale, amplitude);
         ci.cancel();
      }
   }
}
