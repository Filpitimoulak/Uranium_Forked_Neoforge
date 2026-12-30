package dev.uranium.client.mixin.timers;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.uranium.client.timer.PassTimers;
import net.minecraft.client.renderer.ViewArea;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ViewArea.class)
abstract class ViewAreaMixin {
   @ModifyReturnValue(method = "repositionCamera", at = @At("RETURN"))
   private boolean uranium$entered(boolean moved) {
      if (moved) {
         PassTimers.enteredChunk();
      }

      return moved;
   }
}
