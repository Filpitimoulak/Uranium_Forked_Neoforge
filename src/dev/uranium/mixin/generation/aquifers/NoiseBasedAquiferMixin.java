package dev.uranium.mixin.generation.aquifers;

import dev.uranium.generation.water.ColumnAquifer;
import dev.uranium.generation.water.NearbyPools;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.Aquifer.FluidPicker;
import net.minecraft.world.level.levelgen.Aquifer.FluidStatus;
import net.minecraft.world.level.levelgen.Aquifer.NoiseBasedAquifer;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import org.apache.commons.lang3.mutable.MutableDouble;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoiseBasedAquifer.class)
abstract class NoiseBasedAquiferMixin implements ColumnAquifer {
   @Shadow
   @Final
   private static double FLOWING_UPDATE_SIMULARITY;
   @Shadow
   @Final
   private PositionalRandomFactory positionalRandomFactory;
   @Shadow
   @Final
   private long[] aquiferLocationCache;
   @Shadow
   @Final
   private FluidPicker globalFluidPicker;
   @Shadow
   @Final
   private int skipSamplingAboveY;
   @Shadow
   private boolean shouldScheduleFluidUpdate;
   @Unique
   private final NearbyPools uranium$pools = new NearbyPools();

   @Shadow
   private int getIndex(int gridX, int gridY, int gridZ) {
      throw new AssertionError();
   }

   @Shadow
   private FluidStatus getAquiferStatus(int index) {
      throw new AssertionError();
   }

   @Shadow
   private double calculatePressure(int x, int y, int z, MutableDouble barrierNoise, FluidStatus first, FluidStatus second) {
      throw new AssertionError();
   }

   @Shadow
   private static double similarity(int nearest, int next) {
      throw new AssertionError();
   }

   @Shadow
   private static int gridX(int x) {
      throw new AssertionError();
   }

   @Shadow
   private static int gridY(int y) {
      throw new AssertionError();
   }

   @Shadow
   private static int gridZ(int z) {
      throw new AssertionError();
   }

   @Shadow
   private static int fromGridX(int x, int within) {
      throw new AssertionError();
   }

   @Shadow
   private static int fromGridY(int y, int within) {
      throw new AssertionError();
   }

   @Shadow
   private static int fromGridZ(int z, int within) {
      throw new AssertionError();
   }

   @Inject(method = "computeSubstance", at = @At("HEAD"), cancellable = true)
   private void uranium$computeSubstance(int x, int y, int z, double density, CallbackInfoReturnable<@Nullable BlockState> cir) {
      cir.setReturnValue(this.uranium$blockAt(x, y, z, density));
   }

   @Unique
   private @Nullable BlockState uranium$blockAt(int x, int y, int z, double density) {
      this.shouldScheduleFluidUpdate = false;
      if (density > 0.0) {
         return NoiseColumn.SOLID;
      }

      BlockState open = this.globalFluidPicker.computeFluid(x, y, z).at(y);
      if (y <= this.skipSamplingAboveY && !open.is(Blocks.LAVA)) {
         NearbyPools pools = this.uranium$pools;
         int row = gridY(y + 1);
         if (!pools.isFor(x, row, z)) {
            this.uranium$look(pools, x, row, z);
         }

         pools.findTwo(y);
         FluidStatus first = this.getAquiferStatus(pools.first());
         BlockState inside = first.at(y);
         BlockState result = SharedConstants.DEBUG_DISABLE_FLUID_GENERATION ? NoiseColumn.AIR : inside;
         double border = similarity(pools.firstDistance(), pools.secondDistance());
         if (border <= 0.0) {
            this.shouldScheduleFluidUpdate = border >= FLOWING_UPDATE_SIMULARITY && !first.equals(this.getAquiferStatus(pools.second()));
            return result;
         }

         if (inside.is(Blocks.WATER) && this.globalFluidPicker.computeFluid(x, y - 1, z).at(y - 1).is(Blocks.LAVA)) {
            this.shouldScheduleFluidUpdate = true;
            return result;
         }

         pools.findMore(y);
         MutableDouble noise = new MutableDouble(Double.NaN);
         FluidStatus second = this.getAquiferStatus(pools.second());
         if (density + border * this.calculatePressure(x, y, z, noise, first, second) > 0.0) {
            return NoiseColumn.SOLID;
         }

         FluidStatus third = this.getAquiferStatus(pools.third());
         double firstAndThird = similarity(pools.firstDistance(), pools.thirdDistance());
         if (firstAndThird > 0.0 && density + border * firstAndThird * this.calculatePressure(x, y, z, noise, first, third) > 0.0) {
            return NoiseColumn.SOLID;
         }

         double secondAndThird = similarity(pools.secondDistance(), pools.thirdDistance());
         if (secondAndThird > 0.0 && density + border * secondAndThird * this.calculatePressure(x, y, z, noise, second, third) > 0.0) {
            return NoiseColumn.SOLID;
         }

         this.shouldScheduleFluidUpdate = !first.equals(second)
            || secondAndThird >= FLOWING_UPDATE_SIMULARITY && !second.equals(third)
            || firstAndThird >= FLOWING_UPDATE_SIMULARITY && !first.equals(third)
            || firstAndThird >= FLOWING_UPDATE_SIMULARITY
               && similarity(pools.firstDistance(), pools.fourthDistance()) >= FLOWING_UPDATE_SIMULARITY
               && !first.equals(this.getAquiferStatus(pools.fourth()));
         return result;
      } else if (y > this.skipSamplingAboveY) {
         return open;
      } else {
         return SharedConstants.DEBUG_DISABLE_FLUID_GENERATION ? NoiseColumn.AIR : Blocks.LAVA.defaultBlockState();
      }
   }

   @Unique
   private void uranium$look(NearbyPools pools, int x, int row, int z) {
      pools.start(x, row, z);
      int cellX = gridX(x - 5);
      int cellZ = gridZ(z - 5);
      int number = 0;

      for (int sideX = cellX; sideX <= cellX + 1; sideX++) {
         for (int level = row - 1; level <= row + 1; level++) {
            for (int sideZ = cellZ; sideZ <= cellZ + 1; sideZ++) {
               int slot = this.getIndex(sideX, level, sideZ);
               long place = this.aquiferLocationCache[slot];
               if (place == Long.MAX_VALUE) {
                  RandomSource random = this.positionalRandomFactory.at(sideX, level, sideZ);
                  place = BlockPos.asLong(fromGridX(sideX, random.nextInt(10)), fromGridY(level, random.nextInt(9)), fromGridZ(sideZ, random.nextInt(10)));
                  this.aquiferLocationCache[slot] = place;
               }

               pools.put(number++, slot, BlockPos.getX(place), BlockPos.getY(place), BlockPos.getZ(place));
            }
         }
      }
   }

   @Override
   public int uranium$findTop(DensityVolume volume, int x, int z, float[] densities) {
      int blockX = volume.blockX(x);
      int blockZ = volume.blockZ(z);
      int bottom = volume.indexUnchecked(x, 0, z);

      int y;
      for (y = volume.sizeY() - 1; y >= 0 && volume.blockY(y) > this.skipSamplingAboveY; y--) {
         int blockY = volume.blockY(y);
         if (densities[bottom + y] > 0.0F || this.globalFluidPicker.computeFluid(blockX, blockY, blockZ).at(blockY) != NoiseColumn.AIR) {
            return y;
         }
      }

      while (y >= 0) {
         float density = densities[bottom + y];
         if (density > 0.0F || this.uranium$blockAt(blockX, volume.blockY(y), blockZ, density) != NoiseColumn.AIR) {
            return y;
         }

         y--;
      }

      return -1;
   }

   @Override
   public void uranium$fill(NoiseColumn column, DensityVolume volume, int x, int z, int top, float[] densities) {
      int blockX = volume.blockX(x);
      int blockZ = volume.blockZ(z);
      int bottom = volume.indexUnchecked(x, 0, z);

      for (int y = 0; y <= top; y++) {
         float density = densities[bottom + y];
         if (density > 0.0F) {
            column.blocks[y] = NoiseColumn.SOLID;
         } else {
            BlockState block = this.uranium$blockAt(blockX, volume.blockY(y), blockZ, density);
            column.blocks[y] = block;
            if (this.shouldScheduleFluidUpdate && block != NoiseColumn.AIR && block != NoiseColumn.SOLID) {
               column.fluidUpdates.set(y);
            }
         }
      }
   }
}
