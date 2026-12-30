package dev.uranium.client.distant;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.util.List;

/**
 * How full Java's memory really is. Until Java clears it, garbage counts as used, and ZGC may let it pile up to the limit. Far land must not wait for that:
 * only what was left after the last clearing says whether the memory is running out.
 */
final class LandHeap {
   /** Percent of the memory. With less than this left after clearing, the rest is garbage, and Java clears it when it needs the room. */
   private static final int REALLY_FULL = 70;
   /** Just below where LandWorkers.isHeapPressured begins. */
   private static final int NOT_FULL = 81;
   private static final long LOOK_NANOS = 250000000L;
   private static final List<MemoryPoolMXBean> POOLS = ManagementFactory.getMemoryPoolMXBeans().stream().filter(pool -> pool.getType() == MemoryType.HEAP).toList();
   private static long lookedAt;
   private static long kept = -1L;

   private LandHeap() {
   }

   /** Used memory, but garbage never makes it look full. */
   static long used() {
      Runtime runtime = Runtime.getRuntime();
      return used(runtime.totalMemory() - runtime.freeMemory(), kept(), runtime.maxMemory());
   }

   /** kept: 0 as long as nothing has been cleared. Then nobody knows better than before. */
   static long used(long used, long kept, long max) {
      return kept <= 0L || kept >= max / 100L * REALLY_FULL ? used : Math.min(used, max / 100L * NOT_FULL);
   }

   /** What was left after the last clearing, in all parts of the memory together. */
   static long kept() {
      long now = System.nanoTime();
      if (kept < 0L || now - lookedAt >= LOOK_NANOS) {
         lookedAt = now;
         long sum = 0L;

         for (MemoryPoolMXBean pool : POOLS) {
            MemoryUsage left = pool.getCollectionUsage();
            sum += left == null ? 0L : left.getUsed();
         }

         kept = sum;
      }

      return kept;
   }

   static String report() {
      Runtime runtime = Runtime.getRuntime();
      return (runtime.totalMemory() - runtime.freeMemory() >> 20) + " of " + (runtime.maxMemory() >> 20) + " MB of Java's memory used, " + (kept() >> 20) + " MB after the last clearing";
   }
}
