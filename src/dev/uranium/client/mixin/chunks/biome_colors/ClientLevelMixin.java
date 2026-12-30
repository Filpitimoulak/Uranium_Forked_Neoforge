package dev.uranium.client.mixin.chunks.biome_colors;

import com.llamalad7.mixinextras.injector.ModifyReceiver;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.client.mesh.BiomeBlend;
import dev.uranium.client.mesh.TintLayers;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.color.block.BlockTintCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@StandsInFor("net.minecraft.world.level.LevelReader.getBiome")
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
   @ModifyReceiver(
      method = "getBlockTint",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/color/block/BlockTintCache;getColor(Lnet/minecraft/core/BlockPos;)I")
   )
   private BlockTintCache uranium$ownCache(BlockTintCache cache, BlockPos pos) {
      ((TintLayers)cache).uranium$fillWholeLayers();
      return cache;
   }

   @Inject(method = "calculateBlockTint", at = @At(value = "NEW", target = "(IIIIII)Lnet/minecraft/core/Cursor3D;"), cancellable = true)
   private void uranium$blendWholeLayer(BlockPos pos, ColorResolver resolver, CallbackInfoReturnable<Integer> cir, @Local(ordinal = 0) int radius) {
      if ((Class<?>)this.getClass() == ClientLevel.class) {
         int[] layer = BiomeBlend.fillWanted((ClientLevel)(Object)this, pos, radius, resolver);
         if (layer != null) {
            cir.setReturnValue(layer[(pos.getZ() & 15) << 4 | pos.getX() & 15]);
         }
      }
   }
}
