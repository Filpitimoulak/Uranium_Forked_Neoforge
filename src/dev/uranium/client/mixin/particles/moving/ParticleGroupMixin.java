package dev.uranium.client.mixin.particles.moving;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.uranium.client.particle.ParticleTicks;
import dev.uranium.compat.StandsInFor;
import java.util.Queue;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleGroup;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@StandsInFor({
		"net.minecraft.client.particle.ParticleGroup.tickParticle",
		"net.minecraft.world.entity.Entity.collideBoundingBox",
		"net.minecraft.world.entity.Entity.collectCollidersIgnoringWorldBorder",
		"net.minecraft.world.entity.Entity.collideWithShapes",
		"net.minecraft.client.multiplayer.ClientChunkCache.getChunk"
})
@Mixin(ParticleGroup.class)
abstract class ParticleGroupMixin<P extends Particle> {
	@Shadow
	@Final
	protected Queue<P> particles;

	/** Whether the particles that keep to themselves have already had their turn. */
	@Unique
	private boolean uranium$movedTogether;

	@Unique
	private final ParticleTicks uranium$ticks = new ParticleTicks();

	@Shadow
	private void tickParticle(Particle particle) {
	}

	/** The game still goes through all of them in order, moves the others and takes out the ones that are done. */
	@WrapMethod(method = "tickParticles")
	private void uranium$moveTogether(Operation<Void> original) {
		this.uranium$movedTogether = this.uranium$ticks.run(this.particles, this::tickParticle);
		try {
			original.call();
		} finally {
			this.uranium$movedTogether = false;
		}
	}

	@WrapMethod(method = "tickParticle")
	private void uranium$onlyOnce(Particle particle, Operation<Void> original) {
		if (!this.uranium$movedTogether || !ParticleTicks.areAlone(particle.getClass())) {
			original.call(particle);
		}
	}
}
