package dev.uranium.mixin.world.block_shapes;

import dev.uranium.compat.StandsInFor;
import dev.uranium.world.BlockShapeCache;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockBehaviour.BlockStateBase;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockStateBase.class)
@StandsInFor(middleOf = "net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase.initCache")
abstract class BlockStateBaseMixin {
   @Shadow
   private VoxelShape occlusionShape;
   @Shadow
   private boolean solidRender;
   @Shadow
   private VoxelShape[] occlusionShapesByFace;

   @Redirect(
      method = "initCache",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;isShapeFullBlock(Lnet/minecraft/world/phys/shapes/VoxelShape;)Z")
   )
   private boolean uranium$fastFullOcclusion(VoxelShape shape) {
      return BlockShapeCache.isFullBlock(shape);
   }

   @Redirect(
      method = "initCache",
      at = @At(
         value = "FIELD",
         target = "Lnet/minecraft/world/level/block/state/BlockBehaviour$BlockStateBase;DIRECTIONS:[Lnet/minecraft/core/Direction;",
         opcode = 178
      )
   )
   private Direction[] uranium$skipOcclusionLoop() {
      return BlockShapeCache.NO_DIRECTIONS;
   }

   @Inject(
      method = "initCache",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/level/block/Block;propagatesSkylightDown(Lnet/minecraft/world/level/block/state/BlockState;)Z"
      )
   )
   private void uranium$fillOcclusionFaces(CallbackInfo info) {
      if (!this.occlusionShape.isEmpty() && !this.solidRender) {
         this.occlusionShapesByFace = BlockShapeCache.faceOcclusionShapes(this.occlusionShape);
      }
   }
}
