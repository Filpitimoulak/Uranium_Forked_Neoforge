package dev.uranium.client.mixin.entities.kept_states;

import dev.uranium.client.entity.KeptStates;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin implements KeptStates.Holder {
   @Unique
   private KeptStates.@Nullable Kept uranium$kept;

   @Override
   public KeptStates.@Nullable Kept uranium$kept() {
      return this.uranium$kept;
   }

   @Override
   public void uranium$keep(KeptStates.@Nullable Kept kept) {
      this.uranium$kept = kept;
   }
}
