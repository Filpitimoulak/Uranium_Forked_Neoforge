package dev.uranium.client.terrain;

import dev.uranium.mixin.UraniumMixinPlugin;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReferenceArray;
import org.jspecify.annotations.Nullable;

public final class ChangeLog {
   public static final ChangeLog MESHES = new ChangeLog();
   public static final ChangeLog DIRTY = new ChangeLog();
   /** The light of one new chunk marks 216 sections, most of them for the second or third time. More than 192 entries and every list is made anew. */
   public static final boolean LEAVES_OUT_KNOWN = UraniumMixinPlugin.states().isOn("terrain.known_changes");
   static final Object UNKNOWN = new Object();
   private static final int KEPT = 1024;
   private final AtomicInteger next = new AtomicInteger();
   private final AtomicReferenceArray<ChangeLog.Change> last = new AtomicReferenceArray<>(1024);

   public void add(@Nullable Object what) {
      int number = this.next.getAndIncrement();
      this.last.set(number & 1023, new ChangeLog.Change(number, what == null ? UNKNOWN : what));
   }

   int next() {
      return this.next.get();
   }

   Object get(int number) {
      ChangeLog.Change change = this.last.get(number & 1023);
      return change != null && change.number == number ? change.what : UNKNOWN;
   }

   void forget() {
      for (int i = 0; i < 1024; i++) {
         this.last.set(i, null);
      }
   }

   private record Change(int number, Object what) {
   }
}
