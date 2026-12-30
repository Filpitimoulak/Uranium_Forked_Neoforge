package dev.uranium.client.mixin.terrain.narrow_sight;

import dev.uranium.client.terrain.Openings;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(VisibilitySet.class)
abstract class VisibilitySetMixin implements Openings.Holder {
   @Unique
   private volatile @Nullable Openings uranium$openings;

   @Override
   public @Nullable Openings uranium$openings() {
      return this.uranium$openings;
   }

   @Override
   public void uranium$setOpenings(Openings openings) {
      this.uranium$openings = openings;
   }
}
