package dev.uranium.mixin.generation.fixed_trees;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.generation.trees.FarPlants;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.blockscan.BlockScanUtils;
import net.minecraft.world.level.blockscan.BlockStateConsumer;
import net.minecraft.world.level.blockscan.FilteredSectionCache;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge: BlockScanUtilsMixin, for the overloads NeoForge adds that also take a test by place. The plain ones only hand over to them there,
 * so these are the ones every search comes through. Loader.REPLACED_MIXINS leaves the shared one out.
 *
 * Who looks for blocks in a box or in a list of places goes straight into the sections and never asks the world. Sculk counts sensors like that while it grows. Every
 * such search comes through here, whoever began it.
 */
@Mixin(BlockScanUtils.class)
abstract class BlockScanUtilsNeoForgeMixin {
   /** The game leaves out a section without such a block. What waits for it, or what stood there before the plants, isn't in it. */
   @ModifyExpressionValue(
      method = "sectionBasedScan(Lnet/minecraft/world/level/LevelReader;IIIIIILjava/util/function/Predicate;Ljava/util/function/BiPredicate;Lnet/minecraft/world/level/blockscan/BlockStateConsumer;)Z",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;maybeHas(Ljava/util/function/Predicate;)Z")
   )
   private static boolean uranium$lookAnyway(
      boolean has, @Local(argsOnly = true) LevelReader level, @Local(name = "x") int chunkX, @Local(name = "z") int chunkZ
   ) {
      return has || uranium$reachesFar(level, chunkX << 4, chunkZ << 4);
   }

   @WrapOperation(
      method = "sectionBasedScan(Lnet/minecraft/world/level/LevelReader;IIIIIILjava/util/function/Predicate;Ljava/util/function/BiPredicate;Lnet/minecraft/world/level/blockscan/BlockStateConsumer;)Z",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/level/blockscan/BlockScanUtils;findBlocksInSection(Lnet/minecraft/world/level/chunk/LevelChunkSection;Lnet/minecraft/core/BlockPos;IIIIIILjava/util/function/Predicate;Ljava/util/function/BiPredicate;Lnet/minecraft/world/level/blockscan/BlockStateConsumer;)Z"
      )
   )
   private static boolean uranium$findFar(
      LevelChunkSection section,
      BlockPos origin,
      int fromX,
      int fromY,
      int fromZ,
      int toX,
      int toY,
      int toZ,
      Predicate<BlockState> predicate,
      BiPredicate<BlockState, BlockPos> positionPredicate,
      BlockStateConsumer consumer,
      Operation<Boolean> original,
      @Local(argsOnly = true) LevelReader level
   ) {
      if (!uranium$reachesFar(level, origin.getX(), origin.getZ())) {
         return original.call(section, origin, fromX, fromY, fromZ, toX, toY, toZ, predicate, positionPredicate, consumer);
      }

      FarPlants region = (FarPlants)level;
      boolean isBeyond = region.uranium$isBeyond(origin.getX(), origin.getZ());
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

      // In the game's order.
      for (int y = fromY; y <= toY; y++) {
         for (int z = fromZ; z <= toZ; z++) {
            for (int x = fromX; x <= toX; x++) {
               pos.setWithOffset(origin, x, y, z);
               BlockState state = isBeyond ? Blocks.AIR.defaultBlockState()
                  : region.uranium$isFar(pos.getX(), pos.getZ()) ? region.uranium$far(pos) : section.getBlockState(x, y, z);
               if (predicate.test(state) && positionPredicate.test(state, pos) && consumer.apply(pos, state).shouldAbort()) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   @WrapOperation(
      method = "findBlocksWithCache(Lnet/minecraft/world/level/LevelReader;Ljava/lang/Iterable;Ljava/util/function/Predicate;Ljava/util/function/BiPredicate;Lnet/minecraft/world/level/blockscan/BlockStateConsumer;)Z",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/level/blockscan/FilteredSectionCache;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"
      )
   )
   private static @Nullable BlockState uranium$getFar(
      FilteredSectionCache sections,
      BlockPos pos,
      Operation<BlockState> original,
      @Local(argsOnly = true) LevelReader level,
      @Local(argsOnly = true) Predicate<BlockState> predicate,
      @Local(argsOnly = true) BiPredicate<BlockState, BlockPos> positionPredicate
   ) {
      if (level instanceof FarPlants region && region.uranium$isFar(pos.getX(), pos.getZ()) && !level.isOutsideBuildHeight(pos.getY())) {
         BlockState state = region.uranium$far(pos);
         return predicate.test(state) && positionPredicate.test(state, pos) ? state : null;
      }

      if (level instanceof FarPlants region && region.uranium$isBeyond(pos.getX(), pos.getZ())) {
         BlockState air = Blocks.AIR.defaultBlockState();
         return predicate.test(air) && positionPredicate.test(air, pos) ? air : null;
      }

      return original.call(sections, pos);
   }

   /** Whether a part of the chunk with this corner is too far away from the one that gets its plants. One of its own corners is, then. */
   @Unique
   private static boolean uranium$reachesFar(LevelReader level, int x, int z) {
      return level instanceof FarPlants region && (region.uranium$isFar(x, z) || region.uranium$isFar(x + 15, z + 15) || region.uranium$isBeyond(x, z));
   }
}
