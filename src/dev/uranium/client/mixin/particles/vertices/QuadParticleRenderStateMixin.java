package dev.uranium.client.mixin.particles.vertices;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.uranium.client.vertex.DirectVertices;
import dev.uranium.client.vertex.ParticleVertices;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@StandsInFor("net.minecraft.client.renderer.state.level.QuadParticleRenderState.renderVertex")
@Mixin(QuadParticleRenderState.class)
abstract class QuadParticleRenderStateMixin {
	@Inject(method = "renderRotatedQuad", at = @At("HEAD"), cancellable = true)
	private void uranium$writeWholeQuad(VertexConsumer builder, float x, float y, float z, float xRot, float yRot, float zRot, float wRot, float scale,
			float u0, float u1, float v0, float v1, int color, int light, CallbackInfo ci) {
		if (builder instanceof DirectVertices direct && direct.uranium$accepts(DefaultVertexFormat.PARTICLE) && RenderSystem.isOnRenderThread()) {
			ParticleVertices.write(direct, x, y, z, xRot, yRot, zRot, wRot, scale, u0, u1, v0, v1, color, light);
			ci.cancel();
		}
	}
}
