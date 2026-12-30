package dev.uranium.client.mixin.timers;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.timer.PassTimers;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The game has no section of its own for this one. */
@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
   @WrapOperation(
      method = "extract",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/SectionUpdateTracker;repositionCamera(Lnet/minecraft/core/SectionPos;)V")
   )
   private void uranium$moveAlong(SectionUpdateTracker tracker, SectionPos to, Operation<Void> original) {
      PassTimers.enterNextChunk();

      try {
         original.call(tracker, to);
      } finally {
         PassTimers.leave();
      }
   }
}
