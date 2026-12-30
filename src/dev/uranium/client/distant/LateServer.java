package dev.uranium.client.distant;

/** The rule for worlds with fixed trees, where the server has more to do all the time: distant land works with two threads whenever the server is late, also while the player stands still or joins. */
final class LateServer {
   /** Two ticks behind its time, until it is less than one behind. */
   private static final long BEHIND = 100_000_000L;
   private static final long ON_TIME = 50_000_000L;
   private static final int THREADS = 2;
   private boolean isBehind;

   /** behind: how late the server's next tick is, in nanoseconds. True while distant land gives way. */
   boolean givesWay(long behind) {
      if (!this.isBehind && behind > BEHIND) {
         this.isBehind = true;
      } else if (behind < ON_TIME) {
         this.isBehind = false;
      }

      return this.isBehind;
   }

   static int threads(int wanted, boolean givesWay) {
      return givesWay ? Math.min(wanted, THREADS) : wanted;
   }
}
