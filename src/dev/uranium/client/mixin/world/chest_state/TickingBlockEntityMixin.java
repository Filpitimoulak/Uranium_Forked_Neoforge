package dev.uranium.client.mixin.world.chest_state;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.compat.StandsInFor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Before the lid of a chest moves, the game searches the chunk for the block there and asks a set whether a chest may stand in it. The chest knows its own
 * block: the chunk tells it about every change, and takes the chest away when another block comes. The tick itself stays the game's, with every hook on it.
 */
@StandsInFor({"net.minecraft.world.level.chunk.LevelChunk.getBlockState", "net.minecraft.world.level.block.entity.BlockEntityType.isValid"})
@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
abstract class TickingBlockEntityMixin {
   @Shadow
   @Final
   private BlockEntity blockEntity;
   /** The last block that was found to be right. */
   @Unique
   private @Nullable BlockState uranium$right;

   @WrapOperation(
      method = "tick",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunk;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;")
   )
   private BlockState uranium$askTheChest(LevelChunk chunk, BlockPos pos, Operation<BlockState> original) {
      Class<?> kind = this.blockEntity.getClass();
      if (kind == ChestBlockEntity.class || kind == TrappedChestBlockEntity.class || kind == EnderChestBlockEntity.class) {
         Level level = this.blockEntity.getLevel();
         if (level != null && level.isClientSide()) {
            return this.blockEntity.getBlockState();
         }
      }

      return original.call(chunk, pos);
   }

   @WrapOperation(
      method = "tick",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/BlockEntityType;isValid(Lnet/minecraft/world/level/block/state/BlockState;)Z")
   )
   private boolean uranium$stillRight(BlockEntityType<?> type, BlockState state, Operation<Boolean> original) {
      if (state == this.uranium$right) {
         return true;
      }

      boolean right = original.call(type, state);
      this.uranium$right = right ? state : null;
      return right;
   }
}
