package dev.uranium.thread;

import dev.uranium.Uranium;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Java's priorities do nothing on Linux. There a thread that wakes up can wait milliseconds until a chunk worker has used up its share of the
 * processor, and the game has nearly as many workers as the processor has cores. Workers with a higher "nice" value make room sooner.
 * Any program may ask for that, it needs no rights. But there is no way back without them, and a new thread is as nice as the one that
 * starts it. So workers only go behind when all of them are there, and what they give to other threads is handed over by an ordinary one.
 * Never SCHED_IDLE: beside programs that never pause such a worker gets no time at all, and those who wait for it stand still.
 */
public final class Behind {
   /** About a third of an ordinary thread's share when both want the same core. Enough that work others wait for gets done. */
   private static final int NICE = 5;
   private static final int THIS_THREAD = 0;
   /** One in so many stays as it is. So chunks also come when other programs use the whole processor. */
   private static final int ORDINARY = 4;
   private static final int FEWEST_CORES = 8;
   /** Why it isn't possible, for the log; null if it is. Before SET, which fills it. */
   private static String whyNot;
   private static final MethodHandle SET = find();
   private static final ThreadLocal<Boolean> IS_BEHIND = ThreadLocal.withInitial(() -> false);

   private static boolean said;

   private Behind() {
   }

   private static MethodHandle find() {
      int cores = Runtime.getRuntime().availableProcessors();
      if (!System.getProperty("os.name").equals("Linux")) {
         whyNot = "only needed on Linux";
      } else if (cores < FEWEST_CORES) {
         whyNot = "the processor has " + cores + " threads, it needs " + FEWEST_CORES;
      } else if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) {
         whyNot = "this is a server";
      }

      if (whyNot != null) {
         return null;
      }

      try {
         Linker linker = Linker.nativeLinker();
         return linker.downcallHandle(
            linker.defaultLookup().find("setpriority").orElseThrow(),
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT)
         );
      } catch (Throwable e) {
         whyNot = "Java may not call the system: " + e;
         return null;
      }
   }

   public static boolean isPossible() {
      if (whyNot != null && !said) {
         said = true;
         Uranium.LOGGER.info("threads.linux does nothing here: {}", whyNot);
      }

      return SET != null;
   }

   /** The same pool as the game's, but its threads don't end after a minute without work, because new ones would be started by those behind. */
   public static ForkJoinPool workers(int count, ForkJoinPool.ForkJoinWorkerThreadFactory factory, Thread.UncaughtExceptionHandler handler, boolean async) {
      ForkJoinPool pool = new ForkJoinPool(count, factory, handler, async, count, count + 256, 1, null, 365L, TimeUnit.DAYS);
      CountDownLatch all = new CountDownLatch(count);
      AtomicInteger done = new AtomicInteger();
      AtomicInteger behindTheGame = new AtomicInteger();

      for (int i = 0; i < count; i++) {
         boolean behind = i % ORDINARY != 0;
         pool.execute(() -> {
            all.countDown();

            try {
               if (all.await(5L, TimeUnit.SECONDS) && behind) {
                  goBehind();
               }
            } catch (InterruptedException e) {
               Thread.currentThread().interrupt();
            }

            if (IS_BEHIND.get()) {
               behindTheGame.incrementAndGet();
            }

            if (done.incrementAndGet() == count) {
               Uranium.LOGGER.info(
                  "threads.linux: {} of {} chunk workers make room for the game (kernel {}, {} processor threads)",
                  behindTheGame.get(), count, System.getProperty("os.version"), Runtime.getRuntime().availableProcessors()
               );
            }
         });
      }

      return pool;
   }

   /** Only for the thread that calls it, and for as long as it lives. */
   private static void goBehind() {
      try {
         // PRIO_PROCESS is 0, and on Linux it means this one thread.
         IS_BEHIND.set((int)SET.invokeExact(0, THIS_THREAD, NICE) == 0);
      } catch (Throwable e) {
         Uranium.LOGGER.warn("A chunk worker can't be put behind the game", e);
      }
   }

   /** Executors.newCachedThreadPool, whose threads are ordinary ones also when a worker behind needs the next one. */
   public static final class Files extends ThreadPoolExecutor {
      private final LinkedBlockingQueue<Runnable> handedOver = new LinkedBlockingQueue<>();
      private final Thread between = new Thread(this::handOver, "Uranium hands over");
      private int onTheWay;

      public Files(ThreadFactory factory) {
         super(0, Integer.MAX_VALUE, 60L, TimeUnit.SECONDS, new SynchronousQueue<>(), factory);
         this.between.setDaemon(true);
         this.between.start();
      }

      @Override
      public void execute(Runnable task) {
         if (IS_BEHIND.get()) {
            synchronized (this.handedOver) {
               if (!this.isShutdown()) {
                  this.onTheWay++;
                  this.handedOver.add(task);
                  return;
               }
            }
         }

         super.execute(task);
      }

      private void handOver() {
         while (true) {
            try {
               Runnable task = this.handedOver.take();

               try {
                  super.execute(task);
               } finally {
                  synchronized (this.handedOver) {
                     this.onTheWay--;
                     this.handedOver.notifyAll();
                  }
               }
            } catch (InterruptedException e) {
               return;
            } catch (Throwable e) {
               Uranium.LOGGER.error("Work for a file thread could not be handed over", e);
            }
         }
      }

      /** Everything handed in before still gets done, as in the game. */
      @Override
      public void shutdown() {
         synchronized (this.handedOver) {
            boolean interrupted = false;

            while (this.onTheWay > 0) {
               try {
                  this.handedOver.wait();
               } catch (InterruptedException e) {
                  interrupted = true;
               }
            }

            super.shutdown();
            if (interrupted) {
               Thread.currentThread().interrupt();
            }
         }
      }
   }
}
