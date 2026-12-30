package dev.uranium.mixin.generation.fixed_trees;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.distant.PlantWorld;
import dev.uranium.generation.trees.FarPlants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(OreFeature.class)
abstract class OreFeatureMixin {
   /** Asked for each block of each vein, so without WrapOperation: it puts every number into an object, which took a third of the time of all ores. */
   @ModifyExpressionValue(
      method = "doPlace",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;"
      )
   )
   private BlockState uranium$getFar(
      BlockState state, @Local(argsOnly = true) WorldGenLevel level, @Local(name = "orePos") BlockPos.MutableBlockPos pos
   ) {
      if (level instanceof WorldGenRegion) {
         FarPlants region = (FarPlants)level;
         return region.uranium$isFar(pos.getX(), pos.getZ()) ? region.uranium$far(pos) : state;
      }

      return level instanceof PlantWorld world ? world.getBlockState(pos) : state;
   }

   /** Whether the block goes into the section now. */
   @WrapWithCondition(
      method = "doPlace",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;"
      )
   )
   private boolean uranium$setLater(
      LevelChunkSection section,
      int x,
      int y,
      int z,
      BlockState state,
      boolean checkThreading,
      @Local(argsOnly = true) WorldGenLevel level,
      @Local(name = "orePos") BlockPos.MutableBlockPos pos
   ) {
      if (level instanceof WorldGenRegion) {
         FarPlants region = (FarPlants)level;
         if (region.uranium$isFar(pos.getX(), pos.getZ())) {
            region.uranium$setFar(pos.immutable(), state);
            return false;
         }
      } else if (level instanceof PlantWorld world) {
         world.setBlock(pos, state, 0, 0);
         return false;
      }

      return true;
   }
}
