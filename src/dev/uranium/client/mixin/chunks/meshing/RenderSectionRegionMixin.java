package dev.uranium.client.mixin.chunks.meshing;

import dev.uranium.client.mesh.MeshSnapshot;
import dev.uranium.client.mesh.SnapshotRegion;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderSectionRegion.class)
abstract class RenderSectionRegionMixin implements SnapshotRegion {
	@Unique
	private @Nullable MeshSnapshot uranium$snapshot;

	@Override
	public @Nullable MeshSnapshot uranium$snapshot() {
		return this.uranium$snapshot;
	}

	@Override
	public void uranium$setSnapshot(@Nullable MeshSnapshot snapshot) {
		this.uranium$snapshot = snapshot;
	}

	@Inject(method = "getBlockState", at = @At("HEAD"), cancellable = true)
	private void uranium$getBlockState(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
		MeshSnapshot snapshot = this.uranium$snapshot;
		if (snapshot != null) {
			BlockState state = snapshot.getBlockState(pos);
			if (state != null) {
				cir.setReturnValue(state);
			}
		}
	}

	@Inject(method = "getFluidState", at = @At("HEAD"), cancellable = true)
	private void uranium$getFluidState(BlockPos pos, CallbackInfoReturnable<FluidState> cir) {
		MeshSnapshot snapshot = this.uranium$snapshot;
		if (snapshot != null) {
			BlockState state = snapshot.getBlockState(pos);
			if (state != null) {
				cir.setReturnValue(state.getFluidState());
			}
		}
	}
}
