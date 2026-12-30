package dev.uranium.distant;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Function;

/**
 * Things that take long and that several threads want. The first who asks makes it, the others wait for this one thing only, and no lock is held meanwhile:
 * ConcurrentHashMap.computeIfAbsent stops threads that want something else, too. If the one who makes it hangs, the others can be sent on, see {@link #leave}.
 */
final class Once<K, V> {
   private final Map<K, Once.Slot<V>> all = new ConcurrentHashMap<>();
   private final Set<Thread> waiting = ConcurrentHashMap.newKeySet();
   private final V nothing;
   private final LongAdder waited = new LongAdder();

   /** nothing: for those who waited for a thread that hangs or fails. */
   Once(V nothing) {
      this.nothing = nothing;
   }

   V get(K key, Function<K, V> make) {
      Once.Slot<V> slot = this.all.get(key);
      if (slot == null) {
         Once.Slot<V> mine = new Once.Slot<>(Thread.currentThread());
         slot = this.all.putIfAbsent(key, mine);
         if (slot == null) {
            return this.make(key, mine, make);
         }
      }

      if (slot.isDone()) {
         return slot.join();
      }

      Thread me = Thread.currentThread();
      if (slot.by == me) {
         // Needs itself.
         return this.nothing;
      }

      this.waiting.add(me);
      long start = System.nanoTime();

      try {
         return slot.join();
      } finally {
         this.waited.add(System.nanoTime() - start);
         this.waiting.remove(me);
      }
   }

   private V make(K key, Once.Slot<V> mine, Function<K, V> make) {
      V made = this.nothing;

      try {
         made = make.apply(key);
      } finally {
         if (!mine.complete(made)) {
            // The others were sent on. Whoever asks from now on gets it.
            Once.Slot<V> late = new Once.Slot<>(null);
            late.complete(made);
            this.all.replace(key, mine, late);
         }
      }

      return made;
   }

   boolean isWaiting(Thread thread) {
      return this.waiting.contains(thread);
   }

   boolean isMaking(Thread thread) {
      for (Once.Slot<V> slot : this.all.values()) {
         if (slot.by == thread && !slot.isDone()) {
            return true;
         }
      }

      return false;
   }

   /** This thread hangs. Those who wait for it go on without what it was making. */
   void leave(Thread thread) {
      for (Once.Slot<V> slot : this.all.values()) {
         if (slot.by == thread) {
            slot.complete(this.nothing);
         }
      }
   }

   boolean isDone(K key) {
      Once.Slot<V> slot = this.all.get(key);
      return slot != null && slot.isDone();
   }

   /** For things that are kept somewhere else once they are made. */
   void forget(K key) {
      Once.Slot<V> slot = this.all.get(key);
      if (slot != null && slot.isDone()) {
         this.all.remove(key, slot);
      }
   }

   /** Whether it is made or somebody is making it. */
   boolean isBegun(K key) {
      return this.all.containsKey(key);
   }

   /** For reports: how long all threads together have waited for others. */
   long waitedNanos() {
      return this.waited.sum();
   }

   int size() {
      return this.all.size();
   }

   /** What is being made stays, so that nobody makes it a second time. */
   void clear() {
      this.all.values().removeIf(CompletableFuture::isDone);
   }

   private static final class Slot<V> extends CompletableFuture<V> {
      private final Thread by;

      private Slot(Thread by) {
         this.by = by;
      }
   }
}
