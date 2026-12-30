package dev.uranium.mixin.world.redstone_wire;

import dev.uranium.world.WirePower;
import net.minecraft.world.level.block.RedstoneWireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(RedstoneWireBlock.class)
abstract class RedstoneWireBlockMixin implements WirePower.Wire {
   @Shadow
   private boolean shouldSignal;

   @Override
   public void uranium$givePower(boolean on) {
      this.shouldSignal = on;
   }
}
