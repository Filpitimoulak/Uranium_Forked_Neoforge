package dev.uranium.mixin.world.block_shapes;

import dev.uranium.compat.StandsInFor;
import dev.uranium.world.BlockShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase$Cache")
@StandsInFor(
		value = "net.minecraft.world.level.block.SupportType.isSupporting",
		middleOf = "net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase$Cache.<init>"
)
abstract class BlockStateCacheMixin {
	@Shadow
	@Final
	private static Direction[] DIRECTIONS;

	@Shadow
	@Final
	public VoxelShape collisionShape;

	@Shadow
	@Final
	@Mutable
	private boolean[] faceSturdy;

	@Redirect(
			method = "<init>",
			at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/block/state/BlockBehaviour$BlockStateBase$Cache;DIRECTIONS:[Lnet/minecraft/core/Direction;", opcode = Opcodes.GETSTATIC)
	)
	private Direction[] uranium$skipFaceLoop() {
		return BlockShapeCache.canCacheSupport() ? BlockShapeCache.NO_DIRECTIONS : DIRECTIONS;
	}

	@Redirect(
			method = "<init>",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;")
	)
	private VoxelShape uranium$reuseCollisionShape(BlockState state, BlockGetter level, BlockPos pos) {
		return this.collisionShape;
	}

	@Redirect(
			method = "<init>",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;isShapeFullBlock(Lnet/minecraft/world/phys/shapes/VoxelShape;)Z")
	)
	private boolean uranium$fastFullBlock(VoxelShape shape) {
		return BlockShapeCache.isFullBlock(shape);
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void uranium$fillFaceSturdy(BlockState state, CallbackInfo info) {
		if (BlockShapeCache.canCacheSupport()) {
			this.faceSturdy = BlockShapeCache.faceSturdy(state, this.collisionShape);
		}
	}
}
