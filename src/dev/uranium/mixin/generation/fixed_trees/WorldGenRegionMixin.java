package dev.uranium.mixin.generation.fixed_trees;

import dev.uranium.generation.trees.FarPlants;
import dev.uranium.generation.trees.FixedTrees;
import dev.uranium.generation.trees.WaitingBlocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While a chunk gets its plants, places far from it look as if nobody had planted there but this chunk. */
@Mixin(WorldGenRegion.class)
abstract class WorldGenRegionMixin implements FarPlants {
   @Unique
   private boolean uranium$inOrder;
   @Unique
   private int uranium$cornerX;
   @Unique
   private int uranium$cornerZ;
   @Unique
   private @Nullable Long2ObjectOpenHashMap<WaitingBlocks.Waiting> uranium$own;

   @Shadow
   public abstract ChunkAccess getChunk(int chunkX, int chunkZ);

   @Shadow
   public abstract LevelLightEngine getLightEngine();

   @Shadow
   public abstract DimensionType dimensionType();

   @Shadow
   public abstract RegistryAccess registryAccess();

   @Inject(method = "<init>", at = @At("RETURN"))
   private void uranium$look(ServerLevel level, StaticCache2D<GenerationChunkHolder> cache, ChunkStep step, ChunkAccess center, CallbackInfo ci) {
      this.uranium$inOrder = FixedTrees.isActive() && step.targetStatus() == ChunkStatus.FEATURES;
      ChunkPos pos = center.getPos();
      this.uranium$cornerX = pos.getMinBlockX();
      this.uranium$cornerZ = pos.getMinBlockZ();
   }

   @Override
   public boolean uranium$isFar(int x, int z) {
      return this.uranium$inOrder
         && FixedTrees.isFar(this.uranium$cornerX, this.uranium$cornerZ, x, z)
         && Math.abs((x >> 4) - (this.uranium$cornerX >> 4)) <= 1
         && Math.abs((z >> 4) - (this.uranium$cornerZ >> 4)) <= 1
         && WaitingBlocks.isOpen(this.getChunk(x >> 4, z >> 4));
   }

   @Override
   public boolean uranium$isBeyond(int x, int z) {
      return this.uranium$inOrder && FixedTrees.isBeyond(this.uranium$cornerX, this.uranium$cornerZ, x, z);
   }

   @Override
   public BlockState uranium$far(BlockPos pos) {
      WaitingBlocks.Waiting own = this.uranium$own == null ? null : this.uranium$own.get(pos.asLong());
      return own != null ? own.state() : WaitingBlocks.bare(this.getChunk(pos.getX() >> 4, pos.getZ() >> 4), pos);
   }

   @Override
   public void uranium$setFar(BlockPos pos, BlockState state) {
      ChunkAccess chunk = this.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
      if (!chunk.isOutsideBuildHeight(pos.getY())) {
         if (this.uranium$own == null) {
            this.uranium$own = new Long2ObjectOpenHashMap<>();
         }

         WaitingBlocks.Waiting block = WaitingBlocks.add(
            chunk, (this.uranium$cornerX >> 4) - chunk.getPos().x(), (this.uranium$cornerZ >> 4) - chunk.getPos().z(), pos, state
         );
         WaitingBlocks.Waiting earlier = this.uranium$own.put(pos.asLong(), block);
         if (earlier != null) {
            block.takeOver(earlier);
         }
      }
   }

   @Inject(method = "getBlockState", at = @At("HEAD"), cancellable = true)
   private void uranium$getFar(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
      if (this.uranium$isFar(pos.getX(), pos.getZ())) {
         cir.setReturnValue(this.uranium$far(pos));
      } else if (this.uranium$isBeyond(pos.getX(), pos.getZ())) {
         cir.setReturnValue(Blocks.AIR.defaultBlockState());
      }
   }

   @Inject(method = "getFluidState", at = @At("HEAD"), cancellable = true)
   private void uranium$getFarFluid(BlockPos pos, CallbackInfoReturnable<FluidState> cir) {
      if (this.uranium$isFar(pos.getX(), pos.getZ())) {
         cir.setReturnValue(this.uranium$far(pos).getFluidState());
      } else if (this.uranium$isBeyond(pos.getX(), pos.getZ())) {
         cir.setReturnValue(Fluids.EMPTY.defaultFluidState());
      }
   }

   @Inject(method = "getBlockEntity", at = @At("HEAD"), cancellable = true)
   private void uranium$getFarBlockEntity(BlockPos pos, CallbackInfoReturnable<BlockEntity> cir) {
      if (this.uranium$isFar(pos.getX(), pos.getZ())) {
         // Before any plants there is none. One of its own is there at once: whoever sets a chest and fills it doesn't have to ask whether the game gave it one.
         WaitingBlocks.Waiting own = this.uranium$own == null ? null : this.uranium$own.get(pos.asLong());
         cir.setReturnValue(own == null ? null : own.entity(this.registryAccess()));
      } else if (this.uranium$isBeyond(pos.getX(), pos.getZ())) {
         cir.setReturnValue(null);
      }
   }

   @Inject(method = "setBlock", at = @At("HEAD"), cancellable = true)
   private void uranium$setLater(BlockPos pos, BlockState state, int flags, int limit, CallbackInfoReturnable<Boolean> cir) {
      if (this.uranium$isFar(pos.getX(), pos.getZ())) {
         this.uranium$setFar(pos, state);
         cir.setReturnValue(true);
      } else if (this.uranium$inOrder && Math.abs((pos.getX() >> 4) - (this.uranium$cornerX >> 4)) <= 1 && Math.abs((pos.getZ() >> 4) - (this.uranium$cornerZ >> 4)) <= 1) {
         // Further away the game itself says no, and asking for a chunk there can end in an error.
         ChunkAccess chunk = this.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
         WaitingBlocks.keep(chunk, chunk.getSectionIndex(pos.getY()));
      }
   }

   @Inject(method = "getHeight", at = @At("HEAD"), cancellable = true)
   private void uranium$getFarHeight(Heightmap.Types type, int x, int z, CallbackInfoReturnable<Integer> cir) {
      if (this.uranium$isFar(x, z)) {
         cir.setReturnValue(WaitingBlocks.bareHeight(this.getChunk(x >> 4, z >> 4), type, x, z) + 1);
      } else if (this.uranium$isBeyond(x, z)) {
         cir.setReturnValue(((WorldGenRegion)(Object)this).getMinY());
      }
   }

   @Inject(method = "anyHeightMatches", at = @At("HEAD"), cancellable = true)
   private void uranium$anyFarHeight(
      Heightmap.Types type, int minX, int minZ, int maxX, int maxZ, int requiredMinY, int requiredMaxY, CallbackInfoReturnable<Boolean> cir
   ) {
      if (this.uranium$inOrder
         && (FixedTrees.isFar(this.uranium$cornerX, this.uranium$cornerZ, minX, minZ) || FixedTrees.isFar(this.uranium$cornerX, this.uranium$cornerZ, maxX, maxZ))) {
         for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
               int height = ((WorldGenRegion)(Object)this).getHeight(type, x, z);
               if (height >= requiredMinY && height <= requiredMaxY) {
                  cir.setReturnValue(true);
                  return;
               }
            }
         }

         cir.setReturnValue(false);
      }
   }

   /**
    * Crops of a village only stay where there is light. The game asks the light engine, which may be at work on these chunks on another thread, so the answer went
    * by the clock. While it knows nothing of a chunk it says full light from the sky and none from blocks, so that is always the answer here.
    */
   public int getBrightness(LightLayer layer, BlockPos pos) {
      if (this.uranium$inOrder) {
         return layer == LightLayer.SKY && this.dimensionType().hasSkyLight() ? 15 : 0;
      }

      return this.getLightEngine().getLayerListener(layer).getLightValue(pos);
   }

   public int getRawBrightness(BlockPos pos, int darkening) {
      if (this.uranium$inOrder) {
         return Math.max(0, this.getBrightness(LightLayer.SKY, pos) - darkening);
      }

      return this.getLightEngine().getRawBrightness(pos, darkening);
   }
}
