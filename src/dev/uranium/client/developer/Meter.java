package dev.uranium.client.developer;

import java.util.Arrays;

public final class Meter {
   private static final int KEPT = 131072;
   private static final long[] NANOS = new long[131072];
   private static boolean on;
   private static int count;
   private static long last;

   private Meter() {
   }

   static void turn(boolean on) {
      if (on && !Meter.on) {
         last = 0L;
      }

      Meter.on = on;
   }

   static void frameEnded() {
      if (on) {
         long now = System.nanoTime();
         if (last != 0L) {
            NANOS[count++ & 131071] = now - last;
         }

         last = now;
      }
   }

   static void skip() {
      last = 0L;
   }

   static int mark() {
      return count;
   }

   static Meter.Speed since(int mark) {
      int frames = Math.min(count - mark, 131072);
      if (frames <= 0) {
         return Meter.Speed.NONE;
      }

      long[] sorted = new long[frames];

      for (int i = 0; i < frames; i++) {
         sorted[i] = NANOS[count - frames + i & 131071];
      }

      Arrays.sort(sorted);
      long all = 0L;

      for (long nanos : sorted) {
         all += nanos;
      }

      int slow = Math.max(1, frames / 100);
      long slowest = 0L;

      for (int i = frames - slow; i < frames; i++) {
         slowest += sorted[i];
      }

      return new Meter.Speed(frames, frames * 1.0E9 / all, slow * 1.0E9 / slowest, sorted[frames - 1] / 1000000.0);
   }

   static int ago(double seconds) {
      long left = (long)(seconds * 1.0E9);

      int mark;
      for (mark = count; left > 0L && mark > 0 && count - mark < 131072; left -= NANOS[mark & 131071]) {
         mark--;
      }

      return mark;
   }

   static double back(int frames) {
      return frames >= Math.min(count, 131072) ? 0.0 : NANOS[count - 1 - frames & 131071] / 1000000.0;
   }

   public record Speed(int frames, double fps, double low, double worst) {
      static final Meter.Speed NONE = new Meter.Speed(0, 0.0, 0.0, 0.0);
   }
}
