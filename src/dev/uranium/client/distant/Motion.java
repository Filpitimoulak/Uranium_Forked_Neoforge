package dev.uranium.client.distant;

/** Where the player will be soon if they go on as in the last moments. Only Ultra Trees works ahead with it. */
final class Motion {
   /** So many seconds ahead. Elytra fly about 30 blocks a second, so that is a good way beyond the distance in which no tree is guessed. */
   private static final double SECONDS = Integer.getInteger("uranium.distant.trees_ahead", 50);
   /** Wider pieces begin about there, and they never have real trees. */
   private static final double MOST = 2048.0;
   private static final long STEP = 250L;
   /** In blocks per second. Slower is standing still, and faster is a teleport. */
   private static final double SLOWEST = 1.0;
   private static final double FASTEST = 600.0;
   /** So many blocks from one frame to the next are a teleport, however long the frame was: the game never moves on by more than ten ticks in one. */
   private static final double JUMP = 150.0;
   private double lastX = Double.NaN;
   private double lastZ;
   private double x = Double.NaN;
   private double z;
   private double speedX;
   private double speedZ;
   private long at;
   private boolean hasJumped;

   /** Each frame. */
   void at(double x, double z, long now) {
      boolean isJump = Math.hypot(x - this.lastX, z - this.lastZ) > JUMP;
      this.hasJumped |= isJump;
      this.lastX = x;
      this.lastZ = z;
      if (isJump) {
         this.x = Double.NaN;
      }

      if (now - this.at < STEP && !Double.isNaN(this.x)) {
         return;
      }

      double seconds = (now - this.at) / 1000.0;
      double speedX = (x - this.x) / seconds;
      double speedZ = (z - this.z) / seconds;
      if (Double.isNaN(this.x) || Math.hypot(speedX, speedZ) > FASTEST) {
         this.speedX = this.speedZ = 0.0;
      } else {
         // Over about a second, so that a jump to the side doesn't turn everything around.
         double share = Math.min(1.0, seconds);
         this.speedX += (speedX - this.speedX) * share;
         this.speedZ += (speedZ - this.speedZ) * share;
      }

      this.x = x;
      this.z = z;
      this.at = now;
   }

   /** True once after each teleport. */
   boolean takeJump() {
      boolean has = this.hasJumped;
      this.hasJumped = false;
      return has;
   }

   /** Whether there was a teleport that takeJump hasn't told of yet. */
   boolean hasJumped() {
      return this.hasJumped;
   }

   /** Blocks per second, 0 for whoever stands. */
   double speed() {
      double speed = Math.hypot(this.speedX, this.speedZ);
      return speed < SLOWEST ? 0.0 : speed;
   }

   double aheadX() {
      return this.speedX * this.seconds();
   }

   double aheadZ() {
      return this.speedZ * this.seconds();
   }

   private double seconds() {
      double speed = Math.hypot(this.speedX, this.speedZ);
      return speed < SLOWEST ? 0.0 : Math.min(SECONDS, MOST / speed);
   }
}
