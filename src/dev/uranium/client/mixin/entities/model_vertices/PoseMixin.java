package dev.uranium.client.mixin.entities.model_vertices;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.uranium.client.vertex.CubeVertices;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(PoseStack.Pose.class)
abstract class PoseMixin implements CubeVertices.TrustedPose {
	@Shadow
	private boolean trustedNormals;

	@Override
	public boolean uranium$trustedNormals() {
		return this.trustedNormals;
	}
}
