package dev.uranium.mixin.generation.open_sky;

import dev.uranium.generation.sky.ReachOfBuildings;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Beardifier.class)
abstract class BeardifierMixin implements ReachOfBuildings {
   @Shadow
   @Final
   private @Nullable BoundingBox affectedBox;

   @Override
   public @Nullable BoundingBox uranium$affectedBox() {
      return this.affectedBox;
   }
}
