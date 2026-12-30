package dev.uranium.client.mixin.chunks.smooth_light;

import com.mojang.blaze3d.vertex.QuadInstance;
import dev.uranium.client.mesh.MeshSnapshot;
import dev.uranium.client.mesh.SnapshotRegion;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@StandsInFor({
		"net.minecraft.client.renderer.block.BlockModelLighter.prepareQuadShape",
		"net.minecraft.client.renderer.block.BlockModelLighter$Cache.*"
})
@Mixin(BlockModelLighter.class)
abstract class BlockModelLighterMixin {
	@Shadow
	private static float getDirectionalBrightness(CardinalLighting cardinalLighting, BakedQuad quad, Direction actualDirection) {
		throw new AssertionError();
	}

	@Inject(method = "prepareQuadAmbientOcclusion", at = @At("HEAD"), cancellable = true)
	private void uranium$lightFromSnapshot(BlockAndTintGetter level, BlockState state, BlockPos pos, BakedQuad quad, QuadInstance out, CallbackInfo ci) {
		MeshSnapshot snapshot = level instanceof SnapshotRegion region ? region.uranium$snapshot() : null;
		if (snapshot != null && snapshot.smoothLight(state, pos, quad, out)) {
			out.scaleBrightness(getDirectionalBrightness(level.cardinalLighting(), quad, quad.direction()));
			ci.cancel();
		}
	}
}
