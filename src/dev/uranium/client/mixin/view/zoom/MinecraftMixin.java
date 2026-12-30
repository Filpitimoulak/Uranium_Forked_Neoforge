package dev.uranium.client.mixin.view.zoom;

import dev.uranium.compat.PassesOn;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.view.Zoom;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
   @PassesOn("Only while the key for the zoom is held.")
   @WrapOperation(
      method = "handleKeybinds",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen;handleHotbarLoadOrSave(Lnet/minecraft/client/Minecraft;IZZ)V"
      )
   )
   private void uranium$keepHotbar(Minecraft minecraft, int slot, boolean load, boolean save, Operation<Void> original) {
      if (Zoom.isHeldWith(load ? minecraft.options.keyLoadHotbarActivator : minecraft.options.keySaveHotbarActivator)) {
         minecraft.player.getInventory().setSelectedSlot(slot);
      } else {
         original.call(new Object[]{minecraft, slot, load, save});
      }
   }
}
