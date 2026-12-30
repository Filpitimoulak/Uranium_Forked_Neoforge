package dev.uranium.client.menu.page;

import dev.uranium.client.menu.MenuPack;
import dev.uranium.client.menu.draw.GameCanvas;
import dev.uranium.client.menu.draw.GameFont;
import dev.uranium.client.menu.draw.MenuPipeline;
import dev.uranium.client.menu.layout.Frame;
import dev.uranium.client.menu.motion.Motion;
import dev.uranium.client.menu.motion.StartupTransition;
import dev.uranium.client.menu.paint.LogoPainter;
import dev.uranium.client.menu.text.Lettering;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.VanillaPackResources;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

public final class StartupScreen {
   private static final int BLACK = -16777216;
   private static final int RELOAD_LINKS = 26;
   private static final int RELOAD_LINK = 4;
   private static final int RELOAD_LINK_PITCH = 6;
   private static final int RELOAD_BAR_WIDTH = 154;
   private static final int RELOAD_PAD_X = 11;
   private static final int RELOAD_BOX_WIDTH = 176;
   private static final int RELOAD_BOX_HEIGHT = 26;
   private static @Nullable GameCanvas canvas;
   private static @Nullable LogoPainter logoPainter;
   private static @Nullable Lettering logo;
   private static double logoTime = 0.5;
   private static long lastFrameNanos = -1L;
   private static double fadeOutElapsed = -1.0;
   private static boolean revealedMainMenu;
   private static boolean startup = true;
   private static long reloadStartMillis = -1L;
   private static double peakReloadAlpha;
   private static double reloadProgress;
   private static boolean hidingMainLogo;
   private static boolean revealingMainMenu;

   private StartupScreen() {
   }

   public static void preloadShader(VanillaPackResources vanillaPack, ResourceManager vanillaManager) {
      if (!MenuStyle.isUranium()) {
         GameRenderer.preloadUiShader(vanillaManager);
         return;
      }

      Prepared.start();
      List<PackResources> packs = MenuPack.addTo(List.of(vanillaPack.fullResources()));
      if (packs.size() > 1) {
         GameRenderer.preloadUiShader(new MultiPackResourceManager(PackType.CLIENT_RESOURCES, packs));
         MenuPipeline.works();
      } else {
         GameRenderer.preloadUiShader(vanillaManager);
      }
   }

   static boolean hidesMainLogo() {
      return hidingMainLogo;
   }

   static boolean isRevealingMainMenu() {
      return revealingMainMenu;
   }

   public static boolean isActive() {
      return MenuStyle.isUranium() && !Fallback.isActive() && MenuPipeline.works();
   }

   public static boolean isStartup() {
      return startup;
   }

   public static void begin(boolean isStartup, long nowMillis) {
      startup = isStartup;
      reloadStartMillis = nowMillis;
      peakReloadAlpha = 0.0;
      reloadProgress = 0.0;
      lastFrameNanos = -1L;
      fadeOutElapsed = -1.0;
      revealedMainMenu = false;
      if (isStartup) {
         logoTime = 0.5;
      } else if (Menus.areReady()) {
         logoTime = Menus.get().session().time();
      } else {
         logoTime = 0.5;
      }
   }

   public static boolean shouldDismiss(Minecraft minecraft, long fadeOutStart, long nowMillis) {
      if (fadeOutStart < 0L) {
         return false;
      }

      double wallElapsed = Math.max(0.0, (nowMillis - fadeOutStart) / 1000.0);
      boolean motion = MenuSettings.hasAnimation();
      boolean toMain = startup && minecraft.gui.screen() instanceof MainPage;
      boolean done;
      if (toMain) {
         done = StartupTransition.shouldDismissStartup(fadeOutElapsed, wallElapsed, motion);
      } else if (startup) {
         done = StartupTransition.shouldDismissReload(fadeOutElapsed, wallElapsed, 1.0, motion);
      } else {
         done = StartupTransition.shouldDismissReload(fadeOutElapsed, wallElapsed, peakReloadAlpha, motion);
      }

      if (done) {
         finish(toMain);
      }

      return done;
   }

   public static boolean extract(Minecraft minecraft, GuiGraphicsExtractor graphics, float currentProgress, long fadeOutStart, long nowMillis) {
      if (!isActive()) {
         return false;
      }

      try {
         ensureReady(minecraft);
         double dt = stepClock();
         boolean motion = MenuSettings.hasAnimation();
         if (motion) {
            logoTime += dt;
         }

         int width = graphics.guiWidth();
         int height = graphics.guiHeight();
         Frame frame = new Frame(width, height);
         Screen screen = minecraft.gui.screen();
         fadeOutElapsed = StartupTransition.stepFadeOut(fadeOutElapsed, fadeOutStart >= 0L, dt);
         if (startup) {
            if (fadeOutElapsed < 0.0) {
               ARGB.setVector4fFromARGB32(minecraft.gameRenderer.gameRenderState().guiRenderState.clearColorOverride, -16777216);
               int y = StartupTransition.centeredLogoY(frame, logo.height());
               drawLogo(graphics, frame, y, motion, 1.0);
               return true;
            }

            if (screen instanceof MainPage) {
               extractToMainMenu(minecraft, graphics, frame, screen, fadeOutElapsed, motion);
               return true;
            }

            double alpha = StartupTransition.reloadAlpha(1.0, fadeOutElapsed, 1.0, motion);
            if (screen != null) {
               graphics.extractWithoutMouse(() -> screen.extractRenderStateWithTooltipAndSubtitles(graphics));
            }

            int bgAlpha = (int)Math.ceil(Motion.clamp01(alpha) * 255.0);
            if (bgAlpha > 0) {
               graphics.nextStratum();
               graphics.fill(0, 0, width, height, ARGB.color(bgAlpha, 0, 0, 0));
            }

            if (alpha > 0.01) {
               int y = StartupTransition.centeredLogoY(frame, logo.height());
               drawLogo(graphics, frame, y, motion, alpha);
            }

            return true;
         } else {
            if (screen != null) {
               graphics.extractWithoutMouse(() -> screen.extractRenderStateWithTooltipAndSubtitles(graphics));
            } else {
               minecraft.gui.hud.extractDeferredSubtitles();
            }

            double reloadElapsed = reloadStartMillis >= 0L ? Math.max(0.0, (nowMillis - reloadStartMillis) / 1000.0) : 0.0;
            if (fadeOutElapsed < 0.0) {
               peakReloadAlpha = Math.max(peakReloadAlpha, StartupTransition.reloadInAlpha(reloadElapsed, motion));
               reloadProgress = Math.max(reloadProgress, Motion.clamp01(currentProgress));
            } else {
               reloadProgress = 1.0;
            }

            double alpha = StartupTransition.reloadAlpha(reloadElapsed, fadeOutElapsed, peakReloadAlpha, motion);
            if (alpha > 0.004) {
               graphics.nextStratum();
               drawReloadBar(graphics, frame, screen != null, reloadProgress, fadeOutElapsed >= 0.0, motion, alpha);
            }

            return true;
         }
      } catch (RuntimeException | LinkageError e) {
         closeCanvas();
         Fallback.start("LoadingOverlay", e);
         return false;
      }
   }

   private static void extractToMainMenu(Minecraft minecraft, GuiGraphicsExtractor graphics, Frame frame, Screen mainPage, double elapsed, boolean motion) {
      ARGB.setVector4fFromARGB32(minecraft.gameRenderer.gameRenderState().guiRenderState.clearColorOverride, -16777216);
      if (!revealedMainMenu && Menus.areReady()) {
         Menus.get().warmUp(frame.width(), frame.height());
      }

      double veil = StartupTransition.veilAlpha(elapsed, motion);
      if (veil < 0.999) {
         if (!revealedMainMenu) {
            revealedMainMenu = true;
            if (Menus.areReady()) {
               Menus.get().step();
            }
         }

         hidingMainLogo = true;
         revealingMainMenu = true;

         try {
            graphics.extractWithoutMouse(() -> mainPage.extractRenderStateWithTooltipAndSubtitles(graphics));
         } finally {
            hidingMainLogo = false;
            revealingMainMenu = false;
         }
      }

      int veilByte = (int)Math.ceil(Motion.clamp01(veil) * 255.0);
      if (veilByte > 0) {
         graphics.nextStratum();
         graphics.fill(0, 0, frame.width(), frame.height(), ARGB.color(veilByte, 0, 0, 0));
      }

      graphics.nextStratum();
      int y = StartupTransition.logoY(frame, logo.height(), elapsed, motion);
      drawLogo(graphics, frame, y, motion, 1.0);
   }

   private static void drawLogo(GuiGraphicsExtractor graphics, Frame frame, int y, boolean motion, double opacity) {
      Prepared.get().glows().collect();
      canvas.start(frame.width(), frame.height());
      logoPainter.paint(canvas, frame.centreX(), y, logoTime, motion, opacity);
      canvas.finish(graphics);
   }

   private static void drawReloadBar(
      GuiGraphicsExtractor graphics, Frame frame, boolean overScreen, double fraction, boolean done, boolean motion, double alpha
   ) {
      Prepared.get().glows().collect();
      canvas.start(frame.width(), frame.height());
      int boxX = frame.centreX() - 88;
      int boxY = overScreen ? Math.max(8, frame.height() - 56) : 12;
      int barX = boxX + 11;
      int barY = boxY + 17;
      canvas.fill(boxX, boxY, 176, 26, 0, 0.84 * alpha);
      canvas.frame(boxX, boxY, 176, 26, 1919508, alpha);
      String label = Words.of("uranium.loading.resources", "gui.loading");
      String percent = (int)Math.round(Motion.clamp01(fraction) * 100.0) + "%";
      canvas.text(label, barX, boxY + 5, 13041588, alpha);
      canvas.text(percent, barX + 154 - canvas.font().of(percent), boxY + 5, 6487869, alpha);
      int lit = (int)Math.floor(Motion.clamp01(fraction) * 26.0);
      if (lit > 0) {
         canvas.boxGlow(barX, barY, lit * 6 - 2, 4, 0.55 * alpha);
      }

      for (int i = 0; i < 26; i++) {
         int color = i == lit - 1 ? 16777215 : (i < lit ? 6487869 : 1919508);
         canvas.fill(barX + i * 6, barY, 4, 4, color, alpha);
      }

      if (motion && !done && fraction > 0.0 && fraction < 1.0) {
         double sx = barX + Motion.mod(logoTime * 1.3, 1.0) * fraction * 26.0 * 6.0;
         canvas.dotGlow(sx - 2.0, barY, alpha);
         canvas.square(sx, barY, 4, 16777215, alpha);
      }

      canvas.finish(graphics);
   }

   private static void ensureReady(Minecraft minecraft) {
      if (logo == null || logoPainter == null) {
         Prepared prepared = Prepared.get();
         logo = prepared.logo();
         logoPainter = new LogoPainter(logo);
      }

      if (canvas == null) {
         Prepared prepared = Prepared.get();
         GameFont font = new GameFont(prepared.letters(), minecraft.font);
         canvas = new GameCanvas(prepared.glows(), prepared.letters(), font);
      }
   }

   private static double stepClock() {
      long now = System.nanoTime();
      if (lastFrameNanos < 0L) {
         lastFrameNanos = now;
         return 0.0;
      } else {
         double seconds = Math.min(0.05, (now - lastFrameNanos) / 1.0E9);
         lastFrameNanos = now;
         return seconds;
      }
   }

   private static void finish(boolean syncSession) {
      if (syncSession && Menus.areReady()) {
         Menus.get().session().setTime(logoTime);
      }

      lastFrameNanos = -1L;
      fadeOutElapsed = -1.0;
      revealedMainMenu = false;
      closeCanvas();
   }

   private static void closeCanvas() {
      if (canvas != null) {
         canvas.close();
         canvas = null;
      }
   }
}
