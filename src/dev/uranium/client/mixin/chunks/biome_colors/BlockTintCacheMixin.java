package dev.uranium.client.mixin.chunks.biome_colors;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.client.mesh.BiomeBlend;
import dev.uranium.client.mesh.TintLayers;
import java.util.function.ToIntFunction;
import net.minecraft.client.color.block.BlockTintCache;
import net.minecraft.client.color.block.BlockTintCache.CacheData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockTintCache.class)
abstract class BlockTintCacheMixin implements TintLayers {
   @Unique
   private boolean uranium$fillsWholeLayers;

   @Shadow
   private CacheData findOrCreateChunkCache(int x, int z) {
      throw new AssertionError();
   }

   @Override
   public int[] uranium$layerAt(BlockPos pos) {
      return this.findOrCreateChunkCache(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())).getLayer(pos.getY());
   }

   @Override
   public void uranium$fillWholeLayers() {
      if (!this.uranium$fillsWholeLayers) {
         this.uranium$fillsWholeLayers = true;
      }
   }

   @WrapOperation(method = "getColor", at = @At(value = "INVOKE", target = "Ljava/util/function/ToIntFunction;applyAsInt(Ljava/lang/Object;)I"))
   private int uranium$nameLayer(ToIntFunction<BlockPos> source, Object pos, Operation<Integer> original, @Local int[] layer) {
      BiomeBlend.want(this.uranium$fillsWholeLayers ? layer : null);

      try {
         return (Integer)original.call(new Object[]{source, pos});
      } finally {
         BiomeBlend.want(null);
      }
   }
}
