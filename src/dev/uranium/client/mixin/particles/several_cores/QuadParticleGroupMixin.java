package dev.uranium.client.mixin.particles.several_cores;

import dev.uranium.client.particle.ParticleCrew;
import dev.uranium.client.thread.Helpers;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.QuadParticleGroup;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@StandsInFor({
		"net.minecraft.client.particle.SingleQuadParticle.*",
		"net.minecraft.client.particle.Particle.getLightCoords",
		"net.minecraft.client.renderer.state.level.QuadParticleRenderState.add"
})
@Mixin(QuadParticleGroup.class)
abstract class QuadParticleGroupMixin extends ParticleGroup<SingleQuadParticle> {
	@Shadow
	@Final
	private ParticleRenderType particleType;

	@Shadow
	@Final
	private QuadParticleRenderState particleTypeRenderState;

	@Unique
	private @Nullable ParticleCrew uranium$crew;

	/** How many particles were in view in the last frame. */
	@Unique
	private int uranium$shown;

	private QuadParticleGroupMixin(ParticleEngine engine) {
		super(engine);
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void uranium$shareTheWork(Frustum frustum, Camera camera, float partialTick, CallbackInfoReturnable<ParticleGroupRenderState> cir) {
		if (Helpers.areWorthIt(ParticleCrew.nanos(this.particles.size(), this.uranium$shown)) && this.particleTypeRenderState.getClass() == QuadParticleRenderState.class) {
			if (this.uranium$crew == null) {
				this.uranium$crew = new ParticleCrew();
			}

			this.uranium$crew.collect(this.particles, this.particleType, this.particleTypeRenderState, frustum, camera, partialTick, this.uranium$shown);
			this.uranium$countShown(cir);
			cir.setReturnValue(this.particleTypeRenderState);
		}
	}

	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void uranium$countShown(CallbackInfoReturnable<ParticleGroupRenderState> cir) {
		this.uranium$shown = this.particleTypeRenderState.particleCount;
	}
}
