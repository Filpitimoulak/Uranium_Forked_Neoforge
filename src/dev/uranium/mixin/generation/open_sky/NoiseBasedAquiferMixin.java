package dev.uranium.mixin.generation.open_sky;

import dev.uranium.generation.sky.WaterLimit;
import net.minecraft.world.level.levelgen.Aquifer.NoiseBasedAquifer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(NoiseBasedAquifer.class)
abstract class NoiseBasedAquiferMixin implements WaterLimit {
   @Shadow
   @Final
   private int skipSamplingAboveY;

   @Override
   public int uranium$onlySolidAbove() {
      return this.skipSamplingAboveY;
   }
}
