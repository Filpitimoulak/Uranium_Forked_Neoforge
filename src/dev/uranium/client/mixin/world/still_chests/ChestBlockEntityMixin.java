package dev.uranium.client.mixin.world.still_chests;

import dev.uranium.client.entity.StillLid;
import dev.uranium.compat.StandsInFor;
import net.minecraft.world.level.block.entity.ChestLidController;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@StandsInFor({"net.minecraft.world.level.block.entity.ChestBlockEntity.lidAnimateTick", "net.minecraft.world.level.block.ChestBlock.getTicker"})
@Mixin(ChestBlockEntity.class)
abstract class ChestBlockEntityMixin implements StillLid {
   @Shadow
   @Final
   private ChestLidController chestLidController;

   /** Chests of other mods may do more in their tick. */
   @Override
   public boolean uranium$isStill() {
      return ((Object)this.getClass() == ChestBlockEntity.class || (Object)this.getClass() == TrappedChestBlockEntity.class) && ((StillLid)this.chestLidController).uranium$isStill();
   }
}
