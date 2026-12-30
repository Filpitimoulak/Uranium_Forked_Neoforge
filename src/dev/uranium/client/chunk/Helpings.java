package dev.uranium.client.chunk;

/**
 * Spreads work that comes in one heap over a few of the next frames. Only fast frames do that: at 250 frames per second and below everything
 * is done at once, as the game does it. So nothing gets later than a slow frame would show it anyway.
 */
public final class Helpings {
   /** What waits is spread over about this time. */
   private static final long SPREAD = 4000000L;
   /** Nothing waits longer than this for its frame. */
   public static final long LONGEST = 8000000L;
   private long start;
   private long before = SPREAD;
   private long frame = SPREAD;

   /** Once in every frame. */
   public void nextFrame(long now) {
      long time = now - this.start;
      this.start = now;
      // One slow frame between fast ones is what this is made against, so it doesn't count.
      this.frame = Math.min(time, this.before);
      this.before = time;
   }

   public boolean isFast() {
      return this.frame < SPREAD;
   }

   /** How many of those that wait are for this frame: more of a long queue than of a short one, and always at least one. */
   public int share(int waiting) {
      return this.isFast() ? Math.max(1, (int)Math.ceil((double)waiting * Math.max(0L, this.frame) / SPREAD)) : waiting;
   }

   public long frame() {
      return this.frame;
   }
}
