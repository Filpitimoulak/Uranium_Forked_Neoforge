package dev.uranium.client.distant;

import dev.uranium.Uranium;
import java.util.List;
import java.util.function.Supplier;

/** Notices when land is missing in view and nothing changes about it for some seconds, and writes down why. */
final class LandStop {
   static final long LONG = 5000L;
   /** Between two lines in the log. */
   private static final long QUIET = 30000L;
   private int missing;
   private long arrivedAt;
   private long changedAt;
   private long toldAt = -QUIET;
   private boolean isTold;
   private String last = "";
   /** When far land was asked for the last time, and the longest pause between two times since a piece arrived: then the picture stood still, not the land. */
   private long lookedAt;
   private long longestPause;

   /** Pieces have arrived. */
   void arrived(long now) {
      this.arrivedAt = now;
      this.longestPause = 0L;
   }

   /** missing: pieces that are missing in view, 0 also when nobody works on them on purpose. why and who are only asked when it takes too long; who, what each worker does, only goes into the log. */
   void look(int missing, long now, Supplier<String> why, Supplier<List<String>> who) {
      this.longestPause = this.lookedAt == 0L ? 0L : Math.max(this.longestPause, now - this.lookedAt);
      this.lookedAt = now;
      if (missing != this.missing) {
         this.changedAt = now;
         if (this.missing == 0) {
            this.arrivedAt = now;
         }

         this.missing = missing;
      }

      long since = Math.min(this.changedAt, this.arrivedAt);
      if (missing == 0 || now - since < LONG) {
         if (this.isTold) {
            this.isTold = false;
            this.last += ", then it went on";
         }
      } else if (!this.isTold) {
         this.isTold = true;
         this.last = missing + " pieces of distant land are missing in view, and for " + LONG / 1000L + " s nothing changed: " + why.get();
         if (now - this.toldAt >= QUIET) {
            this.toldAt = now;
            Uranium.LOGGER.warn(this.last);
            Uranium.LOGGER.warn(
               "The last piece arrived {} ms ago, their number changed {} ms ago, the longest pause between two frames since a piece arrived was {} ms", now - this.arrivedAt, now - this.changedAt, this.longestPause
            );
            who.get().forEach(Uranium.LOGGER::warn);
         }
      }
   }

   /** Empty if it never happened. */
   String report() {
      return this.last;
   }
}
