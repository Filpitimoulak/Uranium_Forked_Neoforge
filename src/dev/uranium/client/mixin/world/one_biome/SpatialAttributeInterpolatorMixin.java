package dev.uranium.client.mixin.world.one_biome;

import dev.uranium.client.world.OneBiome;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.SpatialAttributeInterpolator;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@StandsInFor({
      "net.minecraft.world.attribute.SpatialAttributeInterpolator.accumulate",
      "net.minecraft.world.attribute.GaussianSampler.sample",
      "net.minecraft.world.level.LevelReader.getBiome",
      "net.minecraft.world.level.chunk.ChunkAccess.getBiome",
      "net.minecraft.world.level.chunk.LevelChunkSection.getBiome"
   })
@Mixin(SpatialAttributeInterpolator.class)
abstract class SpatialAttributeInterpolatorMixin {
   /** All weights together: the game's kernel has 16 in each direction. With one biome alone nobody reads it. */
   private static final double uranium$ALL = 4096.0;

   @Shadow
   public abstract void clear();

   @Shadow
   public abstract SpatialAttributeInterpolator accumulate(double weight, EnvironmentAttributeMap attributes);

   @Inject(method = "sampleBiomes", at = @At("HEAD"), cancellable = true)
   private void uranium$onlyOne(BiomeResolver biomes, Vec3 position, CallbackInfoReturnable<SpatialAttributeInterpolator> cir) {
      if (biomes instanceof ClientLevel level) {
         EnvironmentAttributeMap only = OneBiome.around(level, position);
         if (only != null) {
            this.clear();
            cir.setReturnValue(this.accumulate(uranium$ALL, only));
         }
      }
   }
}
