package dev.uranium.client.mixin.particles.places;

import dev.uranium.client.particle.FloatingParticles;
import java.util.List;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeLayer;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnvironmentAttributeSystem.class)
abstract class EnvironmentAttributeSystemMixin implements FloatingParticles {
   /** Without a value here: this is set while the constructor of the game still runs. */
   @Unique
   private boolean uranium$placesOfOthers;

   @Override
   public boolean uranium$onlyBiomesDecide() {
      return !this.uranium$placesOfOthers;
   }

   @Inject(method = "bakeLayerSampler", at = @At("HEAD"))
   private void uranium$lookForOthers(EnvironmentAttribute<?> attribute, List<? extends EnvironmentAttributeLayer<?>> layers, CallbackInfoReturnable<?> cir) {
      if (attribute == EnvironmentAttributes.AMBIENT_PARTICLES) {
         this.uranium$placesOfOthers = layers.stream()
            .anyMatch(layer -> layer instanceof EnvironmentAttributeLayer.Positional && layer.getClass().getNestHost() != EnvironmentAttributeSystem.class);
      }
   }
}
