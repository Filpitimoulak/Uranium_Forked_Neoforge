package dev.uranium.mixin.generation.fixed_trees;

import dev.uranium.distant.PlantWorld;
import dev.uranium.generation.trees.FarPlants;
import dev.uranium.generation.trees.FixedTrees;
import dev.uranium.generation.trees.WaitingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.BulkSectionAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ores change whole sections without asking the world. */
@Mixin(BulkSectionAccess.class)
abstract class BulkSectionAccessMixin {
   @Shadow
   @Final
   private LevelAccessor level;
   @Shadow
   private @Nullable LevelChunkSection lastSection;
   @Shadow
   private long lastSectionKey;

   @Inject(method = "getSection", at = @At("HEAD"), cancellable = true)
   private void uranium$keep(BlockPos pos, CallbackInfoReturnable<LevelChunkSection> cir) {
      if (this.level instanceof PlantWorld world) {
         // It has no sections. OreFeatureMixin asks the world itself, this one is only there so that it does.
         cir.setReturnValue(world.isOutsideBuildHeight(pos.getY()) ? null : world.getChunk(pos).getSection(0));
         return;
      }

      if (FixedTrees.isActive() && this.level instanceof WorldGenRegion region && (this.lastSection == null || this.lastSectionKey != SectionPos.asLong(pos))) {
         WaitingBlocks.keep(region.getChunk(pos.getX() >> 4, pos.getZ() >> 4), region.getSectionIndex(pos.getY()));
      }
   }

   @Inject(method = "getBlockState", at = @At("HEAD"), cancellable = true)
   private void uranium$getFar(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
      if (this.level instanceof PlantWorld world) {
         cir.setReturnValue(world.getBlockState(pos));
         return;
      }

      if (this.level instanceof FarPlants region && region.uranium$isFar(pos.getX(), pos.getZ())) {
         cir.setReturnValue(region.uranium$far(pos));
      } else if (this.level instanceof FarPlants region && region.uranium$isBeyond(pos.getX(), pos.getZ())) {
         cir.setReturnValue(Blocks.AIR.defaultBlockState());
      }
   }
}
