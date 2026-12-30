package dev.uranium.client.mixin.chunks.meshing;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.uranium.client.mesh.MeshSnapshot;
import dev.uranium.client.mesh.SnapshotRegion;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockModelLighter.Cache.class)
abstract class BlockModelLighterCacheMixin {
	@ModifyExpressionValue(
			method = "getLightCoords",
			at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
					target = "Lnet/minecraft/client/renderer/block/BlockModelLighter$Cache;cachedBrightnessGetter:Lnet/minecraft/util/LightCoordsUtil$BrightnessGetter;")
	)
	private LightCoordsUtil.BrightnessGetter uranium$lightFromSnapshot(LightCoordsUtil.BrightnessGetter original, BlockState state, BlockAndTintGetter level) {
		MeshSnapshot snapshot = level instanceof SnapshotRegion region ? region.uranium$snapshot() : null;
		return snapshot != null ? snapshot : original;
	}

	@Inject(method = "getShadeBrightness", at = @At("HEAD"), cancellable = true)
	private void uranium$shadeFromSnapshot(BlockState state, BlockAndTintGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
		if (level instanceof RenderSectionRegion region) {
			MeshSnapshot snapshot = ((SnapshotRegion) region).uranium$snapshot();
			if (snapshot != null) {
				cir.setReturnValue(snapshot.shadeBrightness(state, region, pos));
			}
		}
	}
}
