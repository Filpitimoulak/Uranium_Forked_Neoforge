package dev.uranium.mixin.threads.linux;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.thread.Behind;
import java.lang.Thread.UncaughtExceptionHandler;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinPool.ForkJoinWorkerThreadFactory;
import java.util.concurrent.ThreadFactory;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Util.class)
abstract class UtilMixin {
   @WrapOperation(method = "makeExecutor", at = @At(value = "NEW", target = "java/util/concurrent/ForkJoinPool"))
   private static ForkJoinPool uranium$behindTheGame(
      int count, ForkJoinWorkerThreadFactory factory, UncaughtExceptionHandler handler, boolean async, Operation<ForkJoinPool> original
   ) {
      return Behind.isPossible() ? Behind.workers(count, factory, handler, async) : original.call(count, factory, handler, async);
   }

   /** Threads that read and write files stay ordinary. */
   @WrapOperation(
      method = "makeIoExecutor",
      at = @At(value = "INVOKE", target = "Ljava/util/concurrent/Executors;newCachedThreadPool(Ljava/util/concurrent/ThreadFactory;)Ljava/util/concurrent/ExecutorService;")
   )
   private static ExecutorService uranium$ordinary(ThreadFactory factory, Operation<ExecutorService> original) {
      return Behind.isPossible() ? new Behind.Files(factory) : original.call(factory);
   }
}
