package dev.uranium.mixin.world.redstone_wire;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.uranium.compat.StandsInFor;
import dev.uranium.world.WirePower;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.redstone.DefaultRedstoneWireEvaluator;
import net.minecraft.world.level.redstone.RedstoneWireEvaluator;
import org.spongepowered.asm.mixin.Mixin;

/** None of these methods is called any more, so every hook there counts, also one at its start. */
@StandsInFor(
   {
         "net.minecraft.world.level.redstone.DefaultRedstoneWireEvaluator.calculateTargetStrength",
         "net.minecraft.world.level.redstone.RedstoneWireEvaluator.getBlockSignal",
         "net.minecraft.world.level.redstone.RedstoneWireEvaluator.getIncomingWireSignal",
         "net.minecraft.world.level.redstone.RedstoneWireEvaluator.getWireSignal",
         "net.minecraft.world.level.block.RedstoneWireBlock.getBlockSignal",
         "net.minecraft.world.level.SignalGetter.getBestNeighborSignal",
         "net.minecraft.world.level.SignalGetter.getSignal",
         "net.minecraft.world.level.SignalGetter.getDirectSignalTo",
         "net.minecraft.world.level.SignalGetter.getDirectSignal",
         "net.minecraft.world.level.Level.getBlockState",
         "net.minecraft.world.level.chunk.LevelChunk.getBlockState"
   }
)
@Mixin(DefaultRedstoneWireEvaluator.class)
abstract class DefaultRedstoneWireEvaluatorMixin extends RedstoneWireEvaluator {
   private DefaultRedstoneWireEvaluatorMixin(RedstoneWireBlock wireBlock) {
      super(wireBlock);
   }

   @WrapMethod(method = "calculateTargetStrength")
   private int uranium$readEachBlockOnce(Level level, BlockPos pos, Operation<Integer> original) {
      // An evaluator of a mod may override what this one asks.
      int power = ((Object)this).getClass() == DefaultRedstoneWireEvaluator.class ? WirePower.of(level, pos, this.wireBlock) : -1;
      return power >= 0 ? power : original.call(level, pos);
   }
}
