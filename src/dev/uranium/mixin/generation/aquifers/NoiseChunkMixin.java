package dev.uranium.mixin.generation.aquifers;

import dev.uranium.generation.water.ColumnAquifer;
import java.util.Arrays;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoiseChunk.class)
abstract class NoiseChunkMixin {
   @Shadow
   @Final
   private DensityVolume volume;
   @Shadow
   @Final
   private Aquifer aquifer;
   @Shadow
   @Final
   private ScopedDensityBuffer densityBuffer;
   @Shadow
   @Final
   private NoiseColumn mutableColumn;

   @Shadow
   private int getColumnMaxY(int x, int z) {
      throw new AssertionError();
   }

   @Inject(method = "findColumnMaxY", at = @At("HEAD"), cancellable = true)
   private static void uranium$findTop(DensityVolume volume, int x, int z, ScopedDensityBuffer densities, Aquifer aquifer, CallbackInfoReturnable<Integer> cir) {
      if (aquifer instanceof ColumnAquifer columns) {
         cir.setReturnValue(columns.uranium$findTop(volume, x, z, densities.asArrayUnsafe()));
      }
   }

   @Inject(method = "prepareColumn", at = @At("HEAD"), cancellable = true)
   private void uranium$prepareColumn(int x, int z, CallbackInfoReturnable<NoiseColumn> cir) {
      if (this.aquifer instanceof ColumnAquifer columns) {
         int var7 = this.getColumnMaxY(x, z);
         NoiseColumn column = this.mutableColumn;
         column.fluidUpdates.clear();
         column.topIndexY = var7;
         column.surfaceGradientX = this.getColumnMaxY(Math.min(x + 1, this.volume.sizeX() - 1), z) - this.getColumnMaxY(Math.max(x - 1, 0), z);
         column.surfaceGradientZ = this.getColumnMaxY(x, Math.min(z + 1, this.volume.sizeZ() - 1)) - this.getColumnMaxY(x, Math.max(z - 1, 0));
         columns.uranium$fill(column, this.volume, x, z, var7, this.densityBuffer.asArrayUnsafe());
         Arrays.fill(column.blocks, var7 + 1, column.blocks.length, NoiseColumn.AIR);
         cir.setReturnValue(column);
      }
   }
}
