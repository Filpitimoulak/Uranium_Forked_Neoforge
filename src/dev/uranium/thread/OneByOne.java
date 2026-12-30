package dev.uranium.thread;

import java.util.ArrayDeque;
import java.util.concurrent.Executor;

/**
 * Hands work on to another executor. Some of them do work at once instead of putting it into a list, the game's server does that once it is stopping. Work that asks for
 * more work would then run inside itself, deeper and deeper. Here it runs after it, in the same order. Where work is put into a list anyway, nothing changes.
 */
public final class OneByOne implements Executor {
   private final Executor to;
   /** What came in while this thread was handing something on. Null: it isn't. */
   private final ThreadLocal<ArrayDeque<Runnable>> waiting = new ThreadLocal<>();

   public OneByOne(Executor to) {
      this.to = to;
   }

   @Override
   public void execute(Runnable work) {
      ArrayDeque<Runnable> outer = this.waiting.get();
      if (outer != null) {
         outer.add(work);
         return;
      }

      ArrayDeque<Runnable> next = new ArrayDeque<>(1);
      this.waiting.set(next);
      Throwable failed = null;

      try {
         for (Runnable now = work; now != null; now = next.poll()) {
            try {
               this.to.execute(now);
            } catch (RuntimeException | Error e) {
               if (failed == null) {
                  failed = e;
               } else if (failed != e) {
                  failed.addSuppressed(e);
               }
            }
         }
      } finally {
         this.waiting.remove();
      }

      if (failed instanceof RuntimeException e) {
         throw e;
      } else if (failed != null) {
         throw (Error)failed;
      }
   }
}
