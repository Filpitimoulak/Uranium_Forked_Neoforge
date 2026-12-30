package dev.uranium.client.chunk;

/** How many sections that nobody has seen yet are copied for the builders in one frame. */
public final class NewSections {
   /** So many always, whatever they cost. */
   private static final int FEWEST = 8;
   /** At least this much time, and a quarter of a frame if that is more. */
   private static final long TIME = 100000L;
   private final Helpings helpings = new Helpings();
   private long start;
   private int taken;
   private boolean someWait;
   private long waitingSince;
   private boolean all;

   public void nextFrame(long now) {
      this.helpings.nextFrame(now);
      this.all = !this.helpings.isFast() || this.someWait && now - this.waitingSince >= Helpings.LONGEST;
      if (!this.someWait) {
         this.waitingSince = now;
      }

      this.someWait = false;
      this.taken = 0;
      this.start = now;
   }

   /** Asked before each of them. False: it stays marked as changed and comes in one of the next frames. */
   public boolean mayTake(long now) {
      if (this.all || this.taken < FEWEST || now - this.start < Math.max(TIME, this.helpings.frame() / 4L)) {
         return true;
      }

      this.someWait = true;
      return false;
   }

   public void took() {
      this.taken++;
   }
}
