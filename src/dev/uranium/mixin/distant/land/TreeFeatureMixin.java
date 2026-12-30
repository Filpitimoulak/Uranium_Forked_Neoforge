package dev.uranium.mixin.distant.land;

import dev.uranium.compat.PassesOn;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.distant.PlantWorld;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TreeFeature.class)
abstract class TreeFeatureMixin {
   @PassesOn("Only for trees that far land works out by itself, never for those of the world.")
   @WrapOperation(method = "place", at = @At(value = "INVOKE", target = "Ljava/util/Optional;map(Ljava/util/function/Function;)Ljava/util/Optional;"))
   private Optional<Boolean> uranium$skipLeaves(
      Optional<BoundingBox> bounds,
      Function<BoundingBox, Boolean> update,
      Operation<Optional<Boolean>> original,
      WorldGenLevel level,
      ChunkGenerator generator,
      RandomSource random,
      BlockPos origin
   ) {
      if (level instanceof PlantWorld world) {
         world.grew((TreeFeature)(Object)this, origin);
         if (!world.isInOrder()) {
            return Optional.of(true);
         }
      }

      // The last step also breaks lilacs and vines that lost their hold, which only fixed trees have to know.
      return (Optional)original.call(new Object[]{bounds, update});
   }
}
