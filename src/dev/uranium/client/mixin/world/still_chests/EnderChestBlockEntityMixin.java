package dev.uranium.client.mixin.world.still_chests;

import dev.uranium.client.entity.StillLid;
import dev.uranium.compat.StandsInFor;
import net.minecraft.world.level.block.entity.ChestLidController;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@StandsInFor({"net.minecraft.world.level.block.entity.EnderChestBlockEntity.lidAnimateTick", "net.minecraft.world.level.block.EnderChestBlock.getTicker"})
@Mixin(EnderChestBlockEntity.class)
abstract class EnderChestBlockEntityMixin implements StillLid {
   @Shadow
   @Final
   private ChestLidController chestLidController;

   /** Chests of other mods may do more in their tick. */
   @Override
   public boolean uranium$isStill() {
      return ((Object)this.getClass() == EnderChestBlockEntity.class) && ((StillLid)this.chestLidController).uranium$isStill();
   }
}
