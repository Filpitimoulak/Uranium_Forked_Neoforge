package dev.uranium.client.timer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.sun.management.OperatingSystemMXBean;
import dev.uranium.Uranium;
import dev.uranium.client.vulkan.VulkanAccess;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Locale;
import java.util.OptionalLong;
import org.jspecify.annotations.Nullable;

/**
 * For the Benchmark: whether a scene waits for the processor or for the graphics card. The processor's clocks are only read at both ends of a scene. The card
 * writes down four times in each frame, nobody waits for them, and outside of a measured scene nothing of it is there.
 */
public final class FrameTimes {
   /** Off until it is measured what it costs: -Duranium.benchmark.times=true. */
   private static final boolean ENABLED = Boolean.getBoolean("uranium.benchmark.times");
   private static final int FRAMES = 4;
   /** Of one frame: its start, the wait for the window, the end of this wait, its end. */
   private static final int MARKS = 4;
   private static final int ALL_MARKS = (1 << MARKS) - 1;
   private static final int[] MARKED = new int[FRAMES];
   private static @Nullable GpuQueryPool pool;
   private static boolean opened;
   private static boolean on;
   private static double period;
   private static int unusedBits;
   private static int slot;
   private static double cardNanos;
   private static int cardFrames;
   private static long thread;
   private static long process;
   private static long began;

   private FrameTimes() {
   }

   /** On the render thread, when a scene begins to be measured. */
   public static void begin() {
      if (ENABLED) {
         open();
         Arrays.fill(MARKED, 0);
         cardNanos = 0.0;
         cardFrames = 0;
         thread = threadNanos();
         process = processNanos();
         began = System.nanoTime();
         on = true;
      }
   }

   /** When it is over: the means of so many frames. */
   public static Times end(int frames) {
      if (!on || frames <= 0) {
         on = false;
         return Times.NONE;
      }

      on = false;
      long spent = threadNanos() - thread;
      long all = processNanos() - process;
      return new Times(
         spent <= 0L ? -1.0 : spent / 1.0E6 / frames, cardFrames == 0 ? -1.0 : cardNanos / 1.0E6 / cardFrames, all <= 0L ? -1.0 : (double)all / Math.max(1L, System.nanoTime() - began)
      );
   }

   private static long threadNanos() {
      try {
         return ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
      } catch (UnsupportedOperationException e) {
         return 0L;
      }
   }

   private static long processNanos() {
      return ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean system ? system.getProcessCpuTime() : 0L;
   }

   private static void open() {
      if (opened) {
         return;
      }

      opened = true;

      try {
         DeviceInfo info = RenderSystem.getDevice().getDeviceInfo();
         int bits = PassTimers.validBits();
         if (bits > 0 && info.timestampPeriod() > 0.0F) {
            pool = RenderSystem.getDevice().createTimestampQueryPool(FRAMES * MARKS);
            period = info.timestampPeriod();
            unusedBits = 64 - bits;
            VulkanAccess.beforeClose(FrameTimes::close);
         }
      } catch (RuntimeException e) {
         Uranium.LOGGER.warn("The Benchmark can't tell the time of the graphics card", e);
      }
   }

   private static void close() {
      on = false;
      opened = false;
      if (pool != null) {
         pool.close();
         pool = null;
      }
   }

   /** The frame's commands are on their way and nothing of the next one has begun. */
   public static void betweenFrames() {
      if (on && pool != null) {
         slot = (slot + 1) % FRAMES;
         finish(slot);
         mark(0);
      }
   }

   public static void beforeWindow() {
      mark(1);
   }

   public static void afterWindow() {
      mark(2);
   }

   public static void beforeSubmit() {
      mark(3);
   }

   private static void mark(int which) {
      // Without its start a frame isn't counted, so it needs no other mark either.
      if (on && pool != null && (which == 0 || (MARKED[slot] & 1) != 0) && (MARKED[slot] & 1 << which) == 0) {
         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         encoder.writeTimestamp(pool, slot * MARKS + which);
         MARKED[slot] |= 1 << which;
      }
   }

   /** The card is done with this frame long ago, or it is left out. */
   private static void finish(int slot) {
      if (MARKED[slot] == ALL_MARKS) {
         OptionalLong[] times = pool.getValues(slot * MARKS, MARKS);
         if (times[0].isPresent() && times[1].isPresent() && times[2].isPresent() && times[3].isPresent()) {
            cardNanos += nanos(times[0], times[1]) + nanos(times[2], times[3]);
            cardFrames++;
         }
      }

      MARKED[slot] = 0;
   }

   private static double nanos(OptionalLong from, OptionalLong to) {
      long ticks = to.getAsLong() - from.getAsLong() << unusedBits >> unusedBits;
      return Math.max(0L, ticks) * period;
   }

   /** Milliseconds of the render thread and of the card in one frame, and how many threads of the processor the whole game kept busy. Below 0: nobody knows. */
   public record Times(double processor, double card, double threads) {
      public static final Times NONE = new Times(-1.0, -1.0, -1.0);

      @Override
      public String toString() {
         if (this.equals(NONE)) {
            return "";
         }

         return "processor " + millis(this.processor) + ", card " + millis(this.card) + ", "
            + (this.threads < 0.0 ? "threads not known" : String.format(Locale.ROOT, "%.1f threads busy", this.threads));
      }

      private static String millis(double millis) {
         return millis < 0.0 ? "not known" : String.format(Locale.ROOT, "%.2f ms", millis);
      }
   }
}
