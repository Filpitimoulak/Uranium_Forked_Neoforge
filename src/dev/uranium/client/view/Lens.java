package dev.uranium.client.view;

final class Lens {
   static final double FIRST = 4.0;
   static final double LEAST = 1.5;
   static final double MOST = 16384.0;
   private static final double NOTCH = Math.log(1.3);
   /** From 32 times on, or the way to the end is long. */
   private static final double LARGE_NOTCH = Math.log(1.6);
   private static final double LARGE = Math.log(32.0);
   private static final double IN = 0.07;
   private static final double OUT = 0.05;
   private static final double DONE = 0.002;
   private static final double SURE = 1.35;
   private double wanted = Math.log(4.0);
   private double now;

   void turn(double notches) {
      double some = Math.clamp(notches, -3.0, 3.0);
      double notch = this.wanted > LARGE + 0.001 || this.wanted > LARGE - 0.001 && some > 0.0 ? LARGE_NOTCH : NOTCH;
      this.wanted = Math.clamp(this.wanted + some * notch, Math.log(1.5), Math.log(MOST));
   }

   void pass(double seconds, boolean held) {
      double target = held ? this.wanted : 0.0;
      this.now = this.now + (target - this.now) * -Math.expm1(-seconds / (held ? 0.07 : 0.05));
      if (Math.abs(target - this.now) < 0.002) {
         this.now = target;
      }

      if (!held) {
         this.wanted = Math.log(4.0);
      }
   }

   void put(double times) {
      this.now = Math.log(Math.clamp(times, 1.0, MOST));
      this.wanted = Math.max(this.now, Math.log(1.5));
   }

   double times() {
      return this.now == 0.0 ? 1.0 : Math.exp(this.now);
   }

   static double times(double scale, double degrees, double ours) {
      double times = scale * Math.tan(Math.toRadians(degrees) / 2.0);
      return times > 1.35 ? times : ours;
   }

   float angle(float degrees) {
      return this.now == 0.0 ? degrees : (float)Math.toDegrees(2.0 * Math.atan(Math.tan(Math.toRadians(degrees) / 2.0) / this.times()));
   }
}
