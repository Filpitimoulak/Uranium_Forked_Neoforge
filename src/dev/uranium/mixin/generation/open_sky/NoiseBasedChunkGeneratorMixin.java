package dev.uranium.mixin.generation.open_sky;

import dev.uranium.generation.sky.OpenSky;
import net.minecraft.core.Holder;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoiseBasedChunkGenerator.class)
abstract class NoiseBasedChunkGeneratorMixin {
   @Shadow
   @Final
   private Holder<NoiseGeneratorSettings> settings;

   @Inject(method = "createNoiseChunk", at = @At("HEAD"))
   private void uranium$lookAtShape(RandomState randomState, DensityVolume volume, ContextMap fields, CallbackInfoReturnable<NoiseChunk> cir) {
      OpenSky.lookAt(this.settings.value());
   }
}
