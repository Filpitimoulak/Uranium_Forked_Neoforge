package dev.uranium.mixin.generation.templates;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.types.Type;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The data fixer works out each change to a kind of data once, and other threads wait for the one that does. A worker of the game takes on other work while it waits:
 * often the next structure, which can need a change that this very worker has begun further down. Then it waits for itself, and all others with it, for good.
 * Whoever waits here now does nothing else. The one who works it out always runs, so the wait ends.
 */
@Mixin(value = Type.class, remap = false)
abstract class TypeMixin {
   @WrapOperation(method = "rewrite", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;join()Ljava/lang/Object;"))
   private Object uranium$onlyWait(CompletableFuture<?> pending, Operation<Object> original) {
      if (!pending.isDone()) {
         uranium$await(pending);
      }

      return original.call(pending);
   }

   @Unique
   private static void uranium$await(CompletableFuture<?> pending) {
      CountDownLatch done = new CountDownLatch(1);
      pending.whenComplete((result, error) -> done.countDown());
      boolean interrupted = false;

      while (true) {
         try {
            done.await();
            break;
         } catch (InterruptedException e) {
            interrupted = true;
         }
      }

      if (interrupted) {
         Thread.currentThread().interrupt();
      }
   }
}
