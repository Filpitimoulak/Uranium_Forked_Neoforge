package dev.uranium.client.mixin.chunks.fabric_blocks;

import dev.uranium.client.mesh.FabricShape;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BakedQuad.class)
abstract class BakedQuadMixin implements FabricShape.Holder {
	@Unique
	private @Nullable FabricShape uranium$fabricShape;

	@Override
	public @Nullable FabricShape uranium$fabricShape() {
		return this.uranium$fabricShape;
	}

	@Override
	public void uranium$setFabricShape(FabricShape shape) {
		this.uranium$fabricShape = shape;
	}
}
