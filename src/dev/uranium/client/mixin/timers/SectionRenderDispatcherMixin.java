package dev.uranium.client.mixin.timers;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.timer.PassTimers;
import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** How long the render thread stands in front of the lock under which the chunk builders copy their meshes. A free lock costs no clock. */
@Mixin(SectionRenderDispatcher.class)
abstract class SectionRenderDispatcherMixin {
   @WrapOperation(method = "lock", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/locks/ReentrantLock;lock()V"))
   private void uranium$wait(ReentrantLock lock, Operation<Void> original) {
      if (!lock.tryLock()) {
         PassTimers.enterChunkLock();

         try {
            original.call(lock);
         } finally {
            PassTimers.leave();
         }
      }
   }
}
