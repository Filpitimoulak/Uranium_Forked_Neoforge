package dev.uranium.client.mixin.particles.removal;

import java.util.ArrayDeque;
import java.util.Queue;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleGroup.class)
abstract class ParticleGroupMixin<P extends Particle> {
   @Shadow
   @Final
   protected ParticleEngine engine;
   @Shadow
   @Final
   protected Queue<P> particles;

   @Shadow
   private void tickParticle(Particle particle) {
   }

   @Inject(method = "tickParticles", at = @At("HEAD"), cancellable = true)
   private void uranium$passThemOn(CallbackInfo ci) {
      if (this.particles.getClass() == ArrayDeque.class) {
         for (int left = this.particles.size(); left > 0; left--) {
            P particle = this.particles.poll();
            this.tickParticle(particle);
            if (particle.isAlive()) {
               this.particles.add(particle);
            } else {
               particle.getParticleLimit().ifPresent(limit -> this.engine.updateCount(limit, -1));
            }
         }

         ci.cancel();
      }
   }
}
