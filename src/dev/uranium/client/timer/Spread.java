package dev.uranium.client.timer;

/**
 * How long something took in hundreds of thousands of frames, in little memory: times that are less than 1.6 % apart share a place, and every place knows
 * how many came and their sum. So a mean over whole places is exact.
 */
final class Spread {
   private static final int BITS = 6;
   private static final int PART = 1 << BITS;
   private static final int PLACES = PART * 36;
   private final int[] counts = new int[PLACES];
   private final long[] sums = new long[PLACES];
   private long count;
   private long sum;

   void add(long nanos) {
      nanos = Math.max(0L, nanos);
      int place = place(nanos);
      this.counts[place]++;
      this.sums[place] += nanos;
      this.count++;
      this.sum += nanos;
   }

   static int place(long nanos) {
      if (nanos < PART) {
         return (int)nanos;
      }

      int power = 63 - Long.numberOfLeadingZeros(nanos);
      int place = (power - BITS + 1) * PART + (int)(nanos >>> power - BITS & PART - 1);
      return Math.min(place, PLACES - 1);
   }

   long count() {
      return this.count;
   }

   long sum() {
      return this.sum;
   }

   double mean() {
      return this.count == 0L ? 0.0 : (double)this.sum / this.count;
   }

   double median() {
      long before = 0L;

      for (int i = 0; i < PLACES; i++) {
         before += this.counts[i];
         if (before * 2L > this.count) {
            return (double)this.sums[i] / this.counts[i];
         }
      }

      return 0.0;
   }

   /** The mean of the slowest ones, at least of one: 0.01 for the slowest 1 %. The benchmarks' 1 % low is made the same way. */
   double slowest(double share) {
      if (this.count == 0L) {
         return 0.0;
      }

      long wanted = Math.max(1L, (long)(this.count * share + 1.0E-9));
      long left = wanted;
      double total = 0.0;

      for (int i = PLACES - 1; i >= 0 && left > 0L; i--) {
         if (this.counts[i] > 0) {
            long taken = Math.min(left, this.counts[i]);
            total += (double)this.sums[i] / this.counts[i] * taken;
            left -= taken;
         }
      }

      return total / wanted;
   }
}
