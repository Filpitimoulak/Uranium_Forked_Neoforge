package dev.uranium.client.mixin.timers;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import dev.uranium.client.timer.PassTimers;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(VulkanCommandEncoder.class)
abstract class VulkanCommandEncoderMixin {
   @WrapMethod(method = "awaitSubmitCompletion")
   private boolean uranium$timeWaiting(long submit, long patience, Operation<Boolean> original) {
      if (patience == 0L) {
         return original.call(submit, patience);
      }

      PassTimers.enterWaitingForCard();

      try {
         return original.call(submit, patience);
      } finally {
         PassTimers.leave();
      }
   }
}
