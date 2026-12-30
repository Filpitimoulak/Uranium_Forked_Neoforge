package dev.uranium.client.mixin.chunks.smooth_light;

import dev.uranium.client.mesh.QuadShape;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BakedQuad.class)
abstract class BakedQuadMixin implements QuadShape.Holder {
	@Unique
	private @Nullable QuadShape uranium$shape;

	@Override
	public @Nullable QuadShape uranium$shape() {
		return this.uranium$shape;
	}

	@Override
	public void uranium$setShape(QuadShape shape) {
		this.uranium$shape = shape;
	}
}
