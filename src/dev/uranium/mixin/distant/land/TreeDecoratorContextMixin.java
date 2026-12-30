package dev.uranium.mixin.distant.land;

import dev.uranium.compat.PassesOn;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.distant.PlantWorld;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator.Context;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Context.class)
abstract class TreeDecoratorContextMixin {
   @PassesOn("Only for trees that far land works out by itself, never for those of the world.")
   @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;sort(Ljava/util/Comparator;)V"))
   private void uranium$sortByCounting(
      ObjectArrayList<BlockPos> blocks, Comparator<BlockPos> byHeight, Operation<Void> original, @Local(argsOnly = true) WorldGenLevel level
   ) {
      if (!(level instanceof PlantWorld) || !PlantWorld.sort(blocks)) {
         original.call(new Object[]{blocks, byHeight});
      }
   }
}
