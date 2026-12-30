package dev.uranium.client.terrain;

import java.util.Arrays;

final class ListChanges {
   static final int MANY = 48;
   private static final int LOOK_AHEAD = 64;
   private final int[] changed = new int[48];
   private int size;

   void clear() {
      this.size = 0;
   }

   boolean addChanged(int place) {
      if (place < 0) {
         return true;
      }

      if (this.size == 48) {
         return false;
      }

      this.changed[this.size++] = place;
      return true;
   }

   static int find(Object[] list, Object section, int from, int to) {
      for (int i = from; i < to; i++) {
         if (list[i] == section) {
            return i;
         }
      }

      return -1;
   }

   boolean tell(Object[] last, int lastCount, Object[] now, int count, ListChanges.Target target) {
      Arrays.sort(this.changed, 0, this.size);
      int added = 0;
      int next = 0;
      int from = 0;
      int to = 0;

      while (to < count) {
         while (next < this.size && this.changed[next] < from) {
            next++;
         }

         int end = next < this.size ? this.changed[next] : lastCount;
         int most = Math.min(end - from, count - to);
         int same = 0;

         while (same < most && last[from + same] == now[to + same]) {
            same++;
         }

         if (same > 0) {
            target.keep(from, to, same);
            from += same;
            to += same;
         } else if (from != end || from >= lastCount) {
            int place = find(last, now[to], from, Math.min(lastCount, from + 64));
            if (place < 0) {
               if (++added > 48 || !target.add(to)) {
                  return false;
               }

               to++;
            } else {
               from = place;
            }
         } else {
            from++;
         }
      }

      return true;
   }

   interface Target {
      void keep(int var1, int var2, int var3);

      boolean add(int var1);
   }
}
