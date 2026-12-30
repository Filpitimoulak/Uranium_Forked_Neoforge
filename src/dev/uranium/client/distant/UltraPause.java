package dev.uranium.client.distant;

/**
 * Ultra Trees rest while somebody flies faster than this computer finishes stages of real trees. Until then land without trees only grows in number, so new land gets guessed ones as with the option
 * switched off. They go on once the player really stands and nothing is missing in the picture, not when a stage is finished in between: otherwise it would change to and fro.
 */
final class UltraPause {
   /** So long no stage was finished in a flight, although trees are missing. In milliseconds. */
   static final long BEHIND = Long.getLong("uranium.distant.ultra_trees_behind_ms", 10000L);
   /** So long the player must have stood still. In milliseconds. */
   static final long STANDING = Long.getLong("uranium.distant.ultra_trees_standing_ms", 5000L);
   /** In blocks per second. Whoever walks or rides doesn't leave the land behind that fast, so a slow stage does no harm. */
   private static final double FLYING = 10.0;
   private boolean isOn;
   /** Since when it has been going on like this: trees are missing in a flight and no stage was finished, or, in a pause, the player stands. 0: it isn't so now. */
   private long since;

   boolean isOn() {
      return this.isOn;
   }

   /** A stage of real trees is in the picture. */
   void finished() {
      this.since = this.isOn ? this.since : 0L;
   }

   /**
    * Each frame. speed: blocks per second. lacksTrees: there is land whose real trees aren't known. isWhole: nothing was missing in the picture at the last look, and that one was made in the pause,
    * so Ultra Trees will know which trees are shown. Gives back whether it has changed.
    */
   boolean look(boolean works, double speed, boolean hasJumped, boolean lacksTrees, boolean isWhole, long now) {
      boolean was = this.isOn;
      if (!works || hasJumped) {
         // After a teleport all land is new.
         this.isOn = false;
         this.since = 0L;
      } else if (this.isOn ? speed == 0.0 : speed >= FLYING && lacksTrees) {
         this.since = this.since == 0L ? now : this.since;
         if (this.isOn ? isWhole && now - this.since >= STANDING : now - this.since >= BEHIND) {
            this.isOn = !this.isOn;
            this.since = 0L;
         }
      } else {
         this.since = 0L;
      }

      return was != this.isOn;
   }
}
