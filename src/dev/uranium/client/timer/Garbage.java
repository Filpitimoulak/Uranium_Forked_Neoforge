package dev.uranium.client.timer;

import com.sun.management.GarbageCollectionNotificationInfo;
import com.sun.management.GcInfo;
import dev.uranium.Uranium;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.management.NotificationEmitter;
import javax.management.openmbean.CompositeData;

/** When Java's garbage collector worked. It tells us afterwards, so that no frame has to ask. */
final class Garbage {
   private static final int KEPT = 20000;
   private static final List<Run> RUNS = new CopyOnWriteArrayList<>();

   private Garbage() {
   }

   static void listen() {
      try {
         for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (collector instanceof NotificationEmitter emitter) {
               emitter.addNotificationListener((notification, back) -> {
                  if (notification.getType().equals(GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION)) {
                     GarbageCollectionNotificationInfo info = GarbageCollectionNotificationInfo.from((CompositeData)notification.getUserData());
                     GcInfo run = info.getGcInfo();
                     if (RUNS.size() < KEPT) {
                        RUNS.add(new Run(info.getGcName(), run.getStartTime(), run.getEndTime()));
                     }
                  }
               }, null, null);
            }
         }
      } catch (RuntimeException | LinkageError e) {
         Uranium.LOGGER.warn("The pass timers do not see the garbage collector", e);
      }
   }

   static List<Run> runs() {
      return List.copyOf(RUNS);
   }

   static void forget() {
      RUNS.clear();
   }

   /** In whole milliseconds since Java started, more is not known. */
   record Run(String collector, long start, long end) {
      boolean meets(double from, double to) {
         return this.start <= to && this.end + 1L >= from;
      }

      /** The game stands still. In a cycle of ZGC and the like it goes on, only slower. */
      boolean stopsTheGame() {
         String name = this.collector.toLowerCase(Locale.ROOT);
         return !name.contains("cycle") && !name.contains("concurrent");
      }

      double within(double from, double to) {
         return Math.max(0.0, Math.min(this.end, to) - Math.max(this.start, from));
      }
   }
}
