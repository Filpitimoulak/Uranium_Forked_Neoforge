package dev.uranium.client.window;

import dev.uranium.client.timer.PassTimers;
import java.util.concurrent.locks.LockSupport;
import org.jspecify.annotations.Nullable;
import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDLInit;

public final class Handover {
   public static final Handover WINDOW = new Handover();
   static final long LONG_WAIT = 2500000L;
   private static final long PATIENCE = 10000000L;
   private static final double NEWEST = 0.1;
   private final Thread thread = new Thread(this::work, "Uranium window");
   private volatile @Nullable Runnable picture;
   private volatile @Nullable Thread waiting;
   private volatile @Nullable Throwable failure;
   private volatile double usualWait = 5000000.0;
   private boolean started;

   public void give(Runnable handover) {
      this.finish();
      if (this.usualWait > 2500000.0) {
         this.time(handover);
      } else {
         if (!this.started) {
            this.started = true;
            this.thread.setDaemon(true);
            this.thread.setPriority(7);
            this.thread.start();
         }

         this.picture = handover;
         LockSupport.unpark(this.thread);
      }
   }

   public boolean isBusy() {
      return this.picture != null;
   }

   public void finish() {
      if (this.picture != null) {
         if (PassTimers.ON) {
            PassTimers.enterWaitingForWindow();
         }

         this.waiting = Thread.currentThread();
         long start = System.nanoTime();

         while (this.picture != null) {
            LockSupport.parkNanos(this, 1000000L);
            // Windows may send the window a message while it takes the picture, and only this thread can answer it.
            if (this.picture != null && System.nanoTime() - start > PATIENCE && SDLInit.SDL_IsMainThread()) {
               SDLEvents.SDL_PumpEvents();
            }
         }

         this.waiting = null;
         if (PassTimers.ON) {
            PassTimers.leave();
         }
      }

      Throwable failed = this.failure;
      if (failed != null) {
         this.failure = null;
         throw new IllegalStateException("The window did not take the picture", failed);
      }
   }

   private void time(Runnable handover) {
      long start = System.nanoTime();
      handover.run();
      this.usualWait = this.usualWait + (System.nanoTime() - start - this.usualWait) * 0.1;
   }

   private void work() {
      while (true) {
         Runnable next = this.picture;
         if (next == null) {
            LockSupport.park(this);
         } else {
            try {
               this.time(next);
            } catch (Throwable e) {
               this.failure = e;
            }

            this.picture = null;
            LockSupport.unpark(this.waiting);
         }
      }
   }
}
