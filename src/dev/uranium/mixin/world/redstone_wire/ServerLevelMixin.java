package dev.uranium.mixin.world.redstone_wire;

import dev.uranium.world.WirePower;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin implements WirePower.Keeps {
   @Unique
   private WirePower.Kept uranium$wires;

   @Override
   public WirePower.Kept uranium$wires() {
      // not in a field's initial value: blocks can already change while the level is being made
      WirePower.Kept wires = this.uranium$wires;
      return wires != null ? wires : (this.uranium$wires = new WirePower.Kept());
   }
}
