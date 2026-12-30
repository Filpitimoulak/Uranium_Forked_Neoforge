package dev.uranium.client.mixin.entities.kept_light;

import dev.uranium.client.entity.KeptLight;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Entity.class)
abstract class EntityMixin implements KeptLight.Holder {
   @Unique
   private @Nullable Object uranium$lightFrom;
   @Unique
   private int uranium$lightMoment;
   @Unique
   private long uranium$lightPlace;
   @Unique
   private int uranium$light;

   @Override
   public boolean uranium$hasLight(Object renderer, int moment, long place) {
      return this.uranium$lightMoment == moment && this.uranium$lightPlace == place && this.uranium$lightFrom == renderer;
   }

   @Override
   public int uranium$light() {
      return this.uranium$light;
   }

   @Override
   public void uranium$keepLight(Object renderer, int moment, long place, int light) {
      this.uranium$lightFrom = renderer;
      this.uranium$lightMoment = moment;
      this.uranium$lightPlace = place;
      this.uranium$light = light;
   }
}
