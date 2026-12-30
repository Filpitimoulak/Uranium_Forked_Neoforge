package dev.uranium.mixin.threads.order;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.uranium.thread.Priorities;
import java.util.concurrent.ForkJoinWorkerThread;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Util.class)
abstract class UtilMixin {
   @ModifyReturnValue(method = "/^lambda\\$makeExecutor\\$/", at = @At("RETURN"), require = 1)
   private static ForkJoinWorkerThread uranium$goAfterTheGame(ForkJoinWorkerThread thread) {
      thread.setPriority(Priorities.CHUNKS);
      return thread;
   }

   @ModifyReturnValue(method = "/^lambda\\$makeIoExecutor\\$/", at = @At("RETURN"), require = 1)
   private static Thread uranium$goAfterTheGame(Thread thread) {
      thread.setPriority(Priorities.CHUNKS);
      return thread;
   }
}
