package dev.uranium.mixin.world.touched_blocks;

import dev.uranium.world.TouchedBlocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockState.class)
abstract class BlockStateMixin implements TouchedBlocks.State {
   @Unique
   private byte uranium$reacts;

   @Override
   public boolean uranium$reacts() {
      if (this.uranium$reacts == 0) {
         this.uranium$reacts = (byte)(TouchedBlocks.findOut((BlockState)(Object)this) ? 1 : 2);
      }

      return this.uranium$reacts == 1;
   }
}
