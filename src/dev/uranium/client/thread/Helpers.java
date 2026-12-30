package dev.uranium.client.thread;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import org.jspecify.annotations.Nullable;

public final class Helpers {
   private static final int COUNT = Math.clamp(Runtime.getRuntime().availableProcessors() / 2 - 1, 0, 3);
   public static final int WORKERS = COUNT + 1;
   private static final int WORTH_IT = 200000;
   private static final Thread[] THREADS = new Thread[COUNT];
   private static volatile Helpers.@Nullable Batch current;
   private static final AtomicReference<Helpers.@Nullable Growing> GROWING = new AtomicReference<>();
   /** So long a helper stays awake for the next piece of growing work. Waking one costs the render thread more than a piece is worth. */
   private static final long PATIENCE = 300000L;

   private Helpers() {
   }

   public static int number() {
      if (Thread.currentThread() instanceof Helpers.Helper helper) {
         return helper.number;
      } else {
         return RenderSystem.isOnRenderThread() ? 0 : -1;
      }
   }

   public static boolean areWorthIt(long nanos) {
      return COUNT > 0 && nanos >= 200000L;
   }

   public static void run(int pieces, long nanos, Helpers.Work work) {
      if (pieces > 1 && areWorthIt(nanos)) {
         Helpers.Batch batch = new Helpers.Batch(work, pieces);
         current = batch;

         for (int i = 0; i < Math.min(COUNT, pieces - 1); i++) {
            LockSupport.unpark(THREADS[i]);
         }

         batch.help(0);

         while (batch.finished.get() < pieces) {
            Thread.onSpinWait();
         }

         current = null;
         Throwable var11 = batch.failure;
         switch (var11) {
            case null:
               return;
            case RuntimeException e:
               throw e;
            case Error e:
               throw e;
            default:
               Throwable e = var11;
               throw new IllegalStateException(e);
         }
      } else {
         for (int i = 0; i < pieces; i++) {
            work.run(i, 0);
         }
      }
   }

   /** Lets some helpers begin with work that is still being put together. False: there is no helper, or they have such work already. */
   public static boolean open(Helpers.Growing work, int helpers) {
      if (COUNT == 0 || !GROWING.compareAndSet(null, work)) {
         return false;
      }

      for (int i = 0; i < Math.min(COUNT, helpers); i++) {
         LockSupport.unpark(THREADS[i]);
      }

      return true;
   }

   /** Nobody new begins with it. Who is at a piece right now goes on with that. */
   public static void close(Helpers.Growing work) {
      GROWING.compareAndSet(work, null);
   }

   static {
      for (int i = 0; i < COUNT; i++) {
         THREADS[i] = new Helpers.Helper(i + 1);
         THREADS[i].start();
      }
   }

   private static final class Batch {
      private final Helpers.Work work;
      private final int pieces;
      private final AtomicInteger next = new AtomicInteger();
      private final AtomicInteger finished = new AtomicInteger();
      private volatile @Nullable Throwable failure;

      private Batch(Helpers.Work work, int pieces) {
         this.work = work;
         this.pieces = pieces;
      }

      private void help(int worker) {
         int piece;
         while ((piece = this.next.getAndIncrement()) < this.pieces) {
            try {
               this.work.run(piece, worker);
            } catch (Throwable e) {
               this.failure = e;
            }

            this.finished.incrementAndGet();
         }
      }
   }

   private static final class Helper extends Thread {
      private final int number;

      private Helper(int number) {
         super("Uranium helper " + number);
         this.number = number;
         this.setDaemon(true);
         this.setPriority(7);
      }

      @Override
      public void run() {
         Helpers.Batch last = null;
         Helpers.Growing left = null;
         long idleSince = 0L;

         while (true) {
            Helpers.Batch batch = Helpers.current;
            if (batch != null && batch != last) {
               batch.help(this.number);
               last = batch;
               continue;
            }

            last = batch;
            Helpers.Growing growing = GROWING.get();
            if (growing == null || growing == left) {
               LockSupport.park(Helpers.class);
               left = null;
               idleSince = 0L;
            } else if (growing.help(this.number)) {
               idleSince = 0L;
            } else if (idleSince == 0L) {
               idleSince = System.nanoTime();
            } else if (System.nanoTime() - idleSince > PATIENCE) {
               left = growing;
            } else {
               Thread.onSpinWait();
            }
         }
      }
   }

   public interface Work {
      void run(int var1, int var2);
   }

   /** Work that gets more pieces while the helpers are at it. */
   public interface Growing {
      /** Does one piece. False: there is none right now. Never throws. */
      boolean help(int worker);
   }
}
