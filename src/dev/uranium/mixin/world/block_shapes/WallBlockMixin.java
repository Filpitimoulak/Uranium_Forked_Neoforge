package dev.uranium.mixin.world.block_shapes;

import dev.uranium.world.BlockShapeCache;
import java.util.function.Function;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WallBlock.class)
abstract class WallBlockMixin {
	@Inject(method = "makeShapes", at = @At("HEAD"), cancellable = true)
	private void uranium$shareWallShapes(float postHeight, float wallTop, CallbackInfoReturnable<Function<BlockState, VoxelShape>> info) {
		info.setReturnValue(BlockShapeCache.wallShapes(postHeight, wallTop));
	}
}
