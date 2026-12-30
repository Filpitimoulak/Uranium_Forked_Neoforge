package dev.uranium.client.mixin.chunks.biome_colors;

import dev.uranium.client.mesh.MeshSnapshot;
import dev.uranium.client.mesh.SnapshotRegion;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reads colours from the section's own snapshot, without taking the tint cache's locks for every block. */
@StandsInFor({
		"net.minecraft.client.multiplayer.ClientLevel.getBlockTint",
		"net.minecraft.client.color.block.BlockTintCache.getColor"
})
@Mixin(RenderSectionRegion.class)
abstract class RenderSectionRegionMixin {
	@Shadow
	@Final
	private ClientLevel level;

	@Inject(method = "getBlockTint", at = @At("HEAD"), cancellable = true)
	private void uranium$tintFromSnapshot(BlockPos pos, ColorResolver resolver, CallbackInfoReturnable<Integer> cir) {
		MeshSnapshot snapshot = this instanceof SnapshotRegion region ? region.uranium$snapshot() : null;
		if (snapshot != null) {
			int color = snapshot.tint(this.level, pos, resolver);
			if (color != MeshSnapshot.NO_TINT) {
				cir.setReturnValue(color);
			}
		}
	}
}
