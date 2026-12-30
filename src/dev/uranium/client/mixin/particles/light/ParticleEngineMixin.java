package dev.uranium.client.mixin.particles.light;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.uranium.client.particle.ParticleLight;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin {
	@WrapMethod(method = "extract")
	private void uranium$shareLight(ParticlesRenderState output, Frustum frustum, Camera camera, float partialTick, Operation<Void> original) {
		ParticleLight.begin();
		try {
			original.call(output, frustum, camera, partialTick);
		} finally {
			ParticleLight.end();
		}
	}
}
