package dev.uranium.client.menu.motion;

import dev.uranium.client.menu.layout.Frame;

public final class StartupTransition {
   public static final double INITIAL_LOGO_TIME = 0.5;
   public static final double SLIDE_SECONDS = 0.5;
   public static final double FADE_DELAY = 0.22;
   public static final double FADE_SECONDS = 0.48;
   public static final double TOTAL_SECONDS = 0.75;
   public static final double RELOAD_SHOW_DELAY = 0.08;
   public static final double RELOAD_FADE_IN = 0.16;
   public static final double RELOAD_FADE_OUT = 0.22;
   public static final double DISMISS_SAFETY_SECONDS = 3.0;

   private StartupTransition() {
   }

   public static double stepFadeOut(double currentElapsed, boolean fadingOut, double dt) {
      if (!fadingOut) {
         return -1.0;
      } else {
         return currentElapsed < 0.0 ? 0.0 : currentElapsed + Math.max(0.0, Math.min(0.05, dt));
      }
   }

   public static boolean shouldDismissStartup(double steppedElapsed, double wallElapsed, boolean motion) {
      if (wallElapsed < 0.0) {
         return false;
      } else {
         return !motion ? true : isStartupDone(steppedElapsed, true) || wallElapsed >= 3.75;
      }
   }

   public static boolean shouldDismissReload(double steppedElapsed, double wallElapsed, double peakInAlpha, boolean motion) {
      if (wallElapsed < 0.0) {
         return false;
      } else {
         return motion && !(peakInAlpha <= 0.004) ? isReloadDone(steppedElapsed, peakInAlpha, true) || wallElapsed >= 3.22 : true;
      }
   }

   public static double smootherstep(double t) {
      double p = Motion.clamp01(t);
      return p * p * p * (p * (p * 6.0 - 15.0) + 10.0);
   }

   public static double easeOut(double t) {
      double p = 1.0 - Motion.clamp01(t);
      return 1.0 - p * p * p;
   }

   public static int centeredLogoY(Frame frame, int logoHeight) {
      return frame.centreY() - logoHeight / 2;
   }

   public static int logoY(Frame frame, int logoHeight, double elapsed, boolean motion) {
      int startY = centeredLogoY(frame, logoHeight);
      int endY = frame.logoY();
      if (elapsed < 0.0) {
         return startY;
      }

      if (!motion) {
         return endY;
      }

      double p = smootherstep(elapsed / 0.5);
      return (int)Math.round(startY + (endY - startY) * p);
   }

   public static double menuVisibility(double elapsed, boolean motion) {
      if (elapsed < 0.0) {
         return 0.0;
      } else {
         return !motion ? 1.0 : easeOut((elapsed - 0.22) / 0.48);
      }
   }

   public static double veilAlpha(double elapsed, boolean motion) {
      return 1.0 - menuVisibility(elapsed, motion);
   }

   public static boolean isStartupDone(double elapsed, boolean motion) {
      return elapsed < 0.0 ? false : !motion || elapsed >= 0.75;
   }

   public static double reloadInAlpha(double elapsed, boolean motion) {
      if (elapsed < 0.08) {
         return 0.0;
      } else {
         return !motion ? 1.0 : easeOut((elapsed - 0.08) / 0.16);
      }
   }

   public static double reloadAlpha(double elapsed, double fadeOutElapsed, double peakInAlpha, boolean motion) {
      if (fadeOutElapsed >= 0.0) {
         return motion && !(peakInAlpha <= 0.0) ? Motion.clamp01(peakInAlpha) * (1.0 - easeOut(fadeOutElapsed / 0.22)) : 0.0;
      } else {
         return reloadInAlpha(elapsed, motion);
      }
   }

   public static boolean isReloadDone(double fadeOutElapsed, double peakInAlpha, boolean motion) {
      return fadeOutElapsed < 0.0 ? false : !motion || peakInAlpha <= 0.004 || fadeOutElapsed >= 0.22;
   }
}
