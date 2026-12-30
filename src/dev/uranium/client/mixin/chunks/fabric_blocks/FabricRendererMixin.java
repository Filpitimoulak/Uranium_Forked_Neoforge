package dev.uranium.client.mixin.chunks.fabric_blocks;

import dev.uranium.client.mesh.MeshSnapshot;
import dev.uranium.client.mesh.SnapshotRegion;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** This class is not part of Fabric API's promises. Should it change, this finds nothing to hook into, and Fabric API does all the work. */
@StandsInFor({
		"net.fabricmc.fabric.impl.client.indigo.renderer.render.TerrainAltModelBlockRendererImpl.*",
		"net.fabricmc.fabric.impl.client.indigo.renderer.render.AltModelBlockRendererImpl.*",
		"net.fabricmc.fabric.impl.client.indigo.renderer.aocalc.AoCalculator.*",
		"net.fabricmc.fabric.impl.client.indigo.renderer.aocalc.FlatLighter.*",
		"net.minecraft.client.renderer.block.BlockModelLighter$Cache.*"
})
@Pseudo
@Mixin(targets = "net.fabricmc.fabric.impl.client.indigo.renderer.render.TerrainAltModelBlockRendererImpl")
abstract class FabricRendererMixin {
	@Inject(
			method = "tesselateBlock(FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;J)V",
			at = @At("HEAD"), cancellable = true, require = 0
	)
	private void uranium$addOrdinaryBlock(float x, float y, float z, BlockAndTintGetter level, BlockPos pos, BlockState state, BlockStateModel model, long seed, CallbackInfo ci) {
		MeshSnapshot snapshot = level instanceof SnapshotRegion region ? region.uranium$snapshot() : null;
		if (snapshot != null && snapshot.fabricBlocks().add(x, y, z, level, pos, state, model, seed)) {
			ci.cancel();
		}
	}
}
