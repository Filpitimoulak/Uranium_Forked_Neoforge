package dev.uranium.mixin.world.path_finding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.compat.StandsInFor;
import dev.uranium.world.PathKinds;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While a way is looked for, no block changes, so the height of the floor is worked out once for each place, not from each of its eight neighbors. The kind of a place is still asked for as often as
 * the game does it: its PathTypeCache is not told of blocks that change without UPDATE_CLIENTS (pistons), and how long such an old entry stays depends on every question and on the size of the cache. */
@StandsInFor(
   value = "net.minecraft.world.level.pathfinder.PathType.isForState",
   middleOf = "net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getFloorLevel"
)
@Mixin(WalkNodeEvaluator.class)
abstract class WalkNodeEvaluatorMixin extends NodeEvaluator {
   @Unique
   private final Long2DoubleOpenHashMap uranium$floors = uranium$noFloors();

   @Unique
   private static Long2DoubleOpenHashMap uranium$noFloors() {
      Long2DoubleOpenHashMap floors = new Long2DoubleOpenHashMap();
      floors.defaultReturnValue(Double.NaN);
      return floors;
   }

   @Inject(method = {"prepare", "done"}, at = @At("HEAD"))
   private void uranium$forget(CallbackInfo ci) {
      this.uranium$floors.clear();
   }

   @WrapMethod(method = "getFloorLevel(Lnet/minecraft/core/BlockPos;)D")
   private double uranium$floorOnce(BlockPos pos, Operation<Double> original) {
      if (this.currentContext == null || !PathKinds.used()) {
         return original.call(pos);
      }

      long key = pos.asLong();
      double floor = this.uranium$floors.get(key);
      if (floor != floor) {
         floor = original.call(pos);
         this.uranium$floors.put(key, floor);
      }

      return floor;
   }

   @ModifyExpressionValue(
      method = "getPathTypeFromState",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/pathfinder/PathType;values()[Lnet/minecraft/world/level/pathfinder/PathType;")
   )
   private static PathType[] uranium$knownKind(PathType[] all, @Local BlockState state) {
      return PathKinds.used() ? PathKinds.of(state, all) : all;
   }
}
