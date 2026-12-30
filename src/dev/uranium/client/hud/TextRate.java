package dev.uranium.client.hud;

import dev.uranium.Uranium;
import dev.uranium.client.view.GuiSize;
import dev.uranium.compat.Additions;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugColumn;
import net.minecraft.client.gui.components.debug.DebugGroupContents;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * view.debug_rate: the lines of F3 are asked at most 30 times a second. In between the same groups are drawn again at the same places by the game's own
 * method, so charts, the pie, and what a group draws itself (the maps of chunks, the lightmap) stay in every frame. Whatever moves or adds a line of
 * itself is asked for at once: another window, GUI size, world, list of entries, chart, or F3 closed in between.
 * If another mod has changed the screen itself, everybody is asked in every frame: it may add lines of its own on the way.
 */
public final class TextRate {
   private static final long PERIOD = 1_000_000_000L / 30L;
   private static boolean resting;
   private static @Nullable Boolean anothersF3;
   private final List<Group> groups = new ArrayList<>();
   private @Nullable Around around;
   private long next;
   private boolean between;

   /** Only between two frames. */
   public static void use(boolean on) {
      resting = !on;
   }

   public void forget() {
      this.around = null;
      this.groups.clear();
   }

   public void startFrame(GuiGraphicsExtractor graphics, boolean profiler, boolean fps, boolean network) {
      this.startFrame(Around.now(graphics, profiler, fps, network), System.nanoTime());
   }

   void startFrame(Around now, long time) {
      this.between = !resting && !isAnothersF3() && now.equals(this.around) && time - this.next < 0L;
      if (!this.between) {
         this.groups.clear();
         // Thirty a second on average, also where the frames don't fit into that evenly.
         // Whoever is asked before the time starts anew, or the next time would run away from the clock.
         long late = time - this.next;
         this.next = this.around != null && late >= 0L && late < PERIOD ? this.next + PERIOD : time + PERIOD;
         this.around = now;
      }
   }

   public static boolean isAnothersF3() {
      if (anothersF3 == null) {
         anothersF3 = Additions.byOthers(DebugScreenOverlay.class) || Additions.byOthers(DebugColumn.class);
         if (anothersF3) {
            Uranium.LOGGER.info("Another mod changes F3 itself, so view.debug_rate does nothing");
         }
      }

      return anothersF3;
   }

   /** True: nobody is asked in this frame. */
   public boolean isBetween() {
      return this.between;
   }

   public void add(DebugGroupContents contents, DebugColumn.Side side, int top, Font font, int width) {
      this.groups.add(new Group(contents, side, top, font, width));
   }

   public void drawAgain(GuiGraphicsExtractor graphics) {
      if (this.between) {
         for (Group group : this.groups) {
            group.contents.extract(graphics, group.top, group.font, group.side, group.width);
         }
      }
   }

   private record Group(DebugGroupContents contents, DebugColumn.Side side, int top, Font font, int width) {
   }

   record Around(
      int guiWidth, int guiHeight, int width, int height, int scale, double exactScale, int ownScale, @Nullable Level level, long entries, boolean profiler, boolean fps, boolean network
   ) {
      static Around now(GuiGraphicsExtractor graphics, boolean profiler, boolean fps, boolean network) {
         Minecraft game = Minecraft.getInstance();
         return new Around(
            graphics.guiWidth(),
            graphics.guiHeight(),
            game.getWindow().getWidth(),
            game.getWindow().getHeight(),
            game.getWindow().getGuiScale(),
            GuiSize.now(),
            game.options.debugGuiScale().get(),
            game.level,
            game.debugEntries.getCurrentlyEnabledVersion(),
            profiler,
            fps,
            network
         );
      }
   }
}
