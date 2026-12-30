package dev.uranium.client.distant;

/**
 * When distant land gives way to the game's own chunks. The server's thread waits for the chunk under a player who moves, and everything stands still until that is made. The threads that make chunks need
 * the same processor as distant land, and on Linux nobody of them goes first. So distant land gives way in a fast flight as soon as the chunk ahead isn't there, before the server is late, and for as long as
 * the server is late, but at most ten seconds after landing. Who stands still, walks or joins a world never comes here.
 */
final class ServerFirst {
   /** Two ticks behind its time, until it is less than one behind. */
   private static final long BEHIND = 100_000_000L;
   private static final long ON_TIME = 50_000_000L;
   /** A server that is late so long after a flight or a jump is still busy with its chunks. */
   private static final long AFTERWARDS = 10_000_000_000L;
   /** Chunks come in rows, so one that is there doesn't say that the next one will be. Without this the threads would change with every row. */
   private static final long STAY = 3_000_000_000L;
   /** Blocks a second. Sprinting and jumping is 7, flying in creative 11, sprinting there 22. */
   static final double FAST = 15.0;
   /** Seconds of flight in which the chunks ahead should be there. */
   private static final double AHEAD = 0.5;
   private boolean givesWay;
   private boolean hasTravelled;
   private long travelled;
   private long until;

   /**
    * now: any clock, behind: how late the server's next tick is, both in nanoseconds. travels: the player flies fast or has just jumped far. isShort: a chunk under or ahead of the player isn't there.
    * True while distant land gives way.
    */
   boolean givesWay(long now, long behind, boolean travels, boolean isShort) {
      if (travels) {
         this.hasTravelled = true;
         this.travelled = now;
      }

      // Also when it gives way already: a world that is always late for another reason must not hold back who has landed.
      boolean isLate = behind > (this.givesWay ? ON_TIME : BEHIND) && this.hasTravelled && now - this.travelled < AFTERWARDS;
      if (isLate || travels && isShort) {
         this.givesWay = true;
         this.until = now + STAY;
      } else if (this.givesWay && now - this.until >= 0L) {
         this.givesWay = false;
      }

      return this.givesWay;
   }

   /** How many blocks ahead of a player with this speed the chunks should be there: one chunk at least, and never beyond the render distance, where none can be. */
   static double ahead(double speed, int renderDistance) {
      return Math.max(16.0, Math.min(speed * AHEAD, (renderDistance - 1) * 16.0));
   }

   /** In a hurry distant land goes before the chunk threads, which the server waits for. */
   static boolean mayHurry(boolean wanted, boolean givesWay) {
      return wanted && !givesWay;
   }

   /** A quarter of the processor while it gives way. */
   static int threads(int wanted, boolean givesWay, int processors) {
      return givesWay ? Math.min(wanted, Math.max(1, processors / 4)) : wanted;
   }
}
