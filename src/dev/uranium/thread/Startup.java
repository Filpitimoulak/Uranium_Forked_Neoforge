package dev.uranium.thread;

import com.mojang.datafixers.DSL.TypeReference;
import dev.uranium.Uranium;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.minecraft.CrashReport;
import net.minecraft.ReportType;
import net.minecraft.util.MemoryReserve;
import net.minecraft.util.datafix.DataFixers;

public final class Startup {
   private Startup() {
   }

   public static void preloadCrashReport() {
      MemoryReserve.allocate();
      Thread loader = new Thread(() -> {
         try {
            new CrashReport("Don't panic!", new Throwable()).getFriendlyReport(ReportType.CRASH);
         } catch (Throwable t) {
            Uranium.LOGGER.debug("Background crash report preload failed", t);
         }
      }, "Uranium crash preload");
      loader.setDaemon(true);
      loader.setPriority(1);
      loader.start();
   }

   public static CompletableFuture<?> optimizeDataFixers(Set<TypeReference> types) {
      CompletableFuture<CompletableFuture<Object>> started = (CompletableFuture)CompletableFuture.<CompletableFuture<?>>supplyAsync(() -> DataFixers.optimize(types), task -> {
         Thread thread = new Thread(task, "Uranium datafixer startup");
         thread.setDaemon(true);
         thread.setPriority(4);
         thread.start();
      });
      return started.thenCompose(Function.identity());
   }
}
