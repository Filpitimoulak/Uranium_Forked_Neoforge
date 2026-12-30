package dev.uranium.client.timer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import dev.uranium.Uranium;
import dev.uranium.client.vulkan.VulkanAccess;
import dev.uranium.mixin.UraniumMixinPlugin;
import dev.uranium.module.Choices;
import dev.uranium.module.Module;
import dev.uranium.module.ModuleStates;
import dev.uranium.module.Modules;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.util.Util;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkQueueFamilyProperties;

/**
 * Timers for each pass of a frame, on the graphics card and on the processor, with uranium.timers=true in uranium.properties. Off, none of their mixins
 * is there, and the few calls in Uranium's own code are gone once Java has seen that ON never changes.
 */
public final class PassTimers {
   public static final boolean ON = UraniumMixinPlugin.timers();
   /** Columns of -slowest.csv: what a frame had to do for chunks. They tell a frame that enters a chunk from one that only gets some. */
   static final List<String> COUNTED = List.of("chunks arrived", "chunks left behind", "entered a chunk", "sections handed out", "draw lists made anew",
      "changed sections searched anew");
   static final int ARRIVED = 0;
   static final int LEFT = 1;
   static final int ENTERED = 2;
   static final int HANDED_OUT = 3;
   static final int DRAWN_ANEW = 4;
   static final int SEARCHED_ANEW = 5;
   static final PassNames PROCESSOR = new PassNames(PassNames.PROCESSOR);
   static final PassNames CARD = new PassNames(PassNames.CARD);
   /** Joining a world is slow in its own way and would hide everything else. */
   private static final double SETTLING = 10.0;
   private static final int FEWEST = 100;
   private static final int WAITING_WINDOW = CARD.number(PassNames.WAITING_WINDOW);
   private static final int LAST_COPY = CARD.number(PassNames.LAST_COPY);
   private static final int CLEARS = CARD.number(PassNames.CLEARS);
   private static final int NOTHING = -1;
   private static final LongAdder BUILT = new LongAdder();
   private static final LongAdder COMPILED = new LongAdder();
   private static final Frame[] FRAMES = new Frame[CardMarks.FRAMES];
   /** The render passes that began while the processor was in each of its passes. */
   private static final List<Map<String, Step>> RENDER_PASSES = Stream.<Map<String, Step>>generate(HashMap::new).limit(PassNames.MOST).toList();
   private static final int[] UPLOADS = new int[PassNames.MOST];
   private static final int[] COPIES = new int[PassNames.MOST];
   private static final int[] COMPUTES = new int[PassNames.MOST];
   private static @Nullable Thread thread;
   private static ProcessorSections sections;
   private static @Nullable CardMarks marks;
   private static String card = "off";
   private static Summary summary = new Summary(PROCESSOR, CARD);
   private static int slot;
   private static Frame frame;
   private static int cardPass = NOTHING;
   private static @Nullable Step group;
   private static double javaStart;
   private static long built;
   private static long compiled;
   private static long worldStart;
   private static long lastLook;
   private static int skipped;
   private static boolean broken;

   private PassTimers() {
   }

   private static boolean isOurs() {
      return thread == Thread.currentThread() && !broken;
   }

   // ---- the processor

   /** The game asks for its profiler at the start of every frame. */
   public static ProfilerFiller listen(ProfilerFiller filler) {
      if (thread == null) {
         start();
      }

      return broken ? filler : ProfilerFiller.combine(filler, sections);
   }

   private static void start() {
      thread = Thread.currentThread();

      for (int i = 0; i < FRAMES.length; i++) {
         FRAMES[i] = new Frame();
      }

      frame = FRAMES[0];
      sections = new ProcessorSections(frame.processor);
      javaStart = ManagementFactory.getRuntimeMXBean().getUptime() - System.nanoTime() / 1.0E6;
      frame.start = millis(System.nanoTime());
      Garbage.listen();
      Uranium.LOGGER.info("The pass timers are on. Files come into the folder uranium-timers");
   }

   private static double millis(long nanos) {
      return javaStart + nanos / 1.0E6;
   }

   public static void enter(String pass) {
      if (isOurs()) {
         sections.enter(pass);
      }
   }

   public static void leave() {
      if (isOurs()) {
         sections.leave();
      }
   }

   public static void enterFarLand() {
      enter(PassNames.FAR_LAND);
   }

   public static void enterTerrainSearch() {
      enter(PassNames.TERRAIN_SEARCH);
   }

   public static void enterWaitingForCard() {
      enter(PassNames.WAITING);
   }

   public static void enterWaitingForWindow() {
      enter(PassNames.WAITING_WINDOW);
   }

   public static void enterCompiling() {
      enter(PassNames.COMPILING);
   }

   /** On the network's thread the same methods run once before, that doesn't count. */
   public static void enterNewChunk() {
      if (isOurs()) {
         frame.counted[ARRIVED]++;
         sections.enter(PassNames.NEW_CHUNKS);
      }
   }

   public static void enterOldChunk() {
      if (isOurs()) {
         frame.counted[LEFT]++;
         sections.enter(PassNames.OLD_CHUNKS);
      }
   }

   public static void enterNextChunk() {
      enter(PassNames.NEXT_CHUNK);
   }

   public static void enterChunkLock() {
      enter(PassNames.CHUNK_LOCK);
   }

   public static void enteredChunk() {
      count(ENTERED);
   }

   public static void sectionHandedOut() {
      count(HANDED_OUT);
   }

   /** Too much had changed since the last frame, so all visible sections were gone through and not only the changed ones. */
   public static void drawListsMadeAnew() {
      count(DRAWN_ANEW);
   }

   public static void changedSearchedAnew() {
      count(SEARCHED_ANEW);
   }

   private static void count(int what) {
      if (isOurs()) {
         frame.counted[what]++;
      }
   }

   public static void sectionBuilt() {
      BUILT.increment();
   }

   public static void pipelineCompiled() {
      COMPILED.increment();
   }

   // ---- the card

   private static void card(int pass, CardMarks.Writer writer) {
      if (pass != cardPass && marks != null) {
         cardPass = pass;
         marks.mark(frame, slot, pass, false, writer);
      }
   }

   public static void beginPass(CommandEncoder encoder, String label) {
      if (isOurs()) {
         Map<String, Step> known = RENDER_PASSES.get(sections.pass());
         group = known.get(label);
         if (group == null) {
            group = new Step(null, PassNames.renderPass(sections.passName(), label), CARD, PassNames::group);
            if (known.size() < 256) {
               known.put(label, group);
            }
         }

         card(group.pass, encoder::writeTimestamp);
      }
   }

   public static void endPass() {
      if (isOurs()) {
         group = null;
      }
   }

   public static void beginGroup(String label) {
      if (isOurs() && group != null) {
         group = group.below(label);
      }
   }

   public static void endGroup() {
      if (isOurs() && group != null && group.above != null) {
         group = group.above;
      }
   }

   /** The mark is set at the first draw, so groups without any cost nothing. */
   public static void draw(CardMarks.Writer pass, long draws, long commands, long indices) {
      if (isOurs() && group != null) {
         int now = group.pass;
         card(now, pass);
         frame.draws[now] += draws;
         frame.commands[now] += commands;
         frame.indices[now] += indices;
      }
   }

   public static void pipeline() {
      if (isOurs() && group != null) {
         frame.pipelines[group.pass]++;
      }
   }

   /** A render pass stops for a compute shader and goes on afterwards. */
   public static void computeInPass(CardMarks.Writer pass) {
      if (isOurs() && group != null) {
         card(group.below(PassNames.COMPUTE).pass, pass);
      }
   }

   public static void compute() {
      if (isOurs()) {
         int processor = sections.pass();
         if (COMPUTES[processor] == 0) {
            COMPUTES[processor] = 1 + CARD.number(PassNames.compute(sections.passName()));
         }

         card(COMPUTES[processor] - 1, encoder()::writeTimestamp);
      }
   }

   public static void upload(CommandEncoder encoder, long bytes) {
      if (isOurs()) {
         int processor = sections.pass();
         if (UPLOADS[processor] == 0) {
            UPLOADS[processor] = 1 + CARD.number(PassNames.upload(sections.passName()));
         }

         int pass = UPLOADS[processor] - 1;
         card(pass, encoder::writeTimestamp);
         frame.bytes[pass] += bytes;
      }
   }

   public static void copy(CommandEncoder encoder) {
      if (isOurs()) {
         int processor = sections.pass();
         if (COPIES[processor] == 0) {
            COPIES[processor] = 1 + CARD.number(PassNames.copy(sections.passName()));
         }

         card(COPIES[processor] - 1, encoder::writeTimestamp);
      }
   }

   public static void clear(CommandEncoder encoder) {
      if (isOurs()) {
         card(CLEARS, encoder::writeTimestamp);
      }
   }

   public static void lastCopy() {
      if (isOurs()) {
         card(LAST_COPY, encoder()::writeTimestamp);
      }
   }

   /** In front of the point where the card waits until the window gives it a picture to fill. */
   public static void waitForWindow() {
      if (isOurs()) {
         card(WAITING_WINDOW, encoder()::writeTimestamp);
      }
   }

   private static CommandEncoder encoder() {
      return RenderSystem.getDevice().createCommandEncoder();
   }

   // ---- from frame to frame

   public static void beforeSubmit() {
      if (isOurs() && marks != null) {
         try {
            marks.mark(frame, slot, NOTHING, true, encoder()::writeTimestamp);
         } catch (RuntimeException e) {
            stop(e);
         }
      }
   }

   public static void afterSubmit() {
      if (isOurs()) {
         try {
            next(Minecraft.getInstance());
         } catch (RuntimeException e) {
            stop(e);
         }
      }
   }

   private static void next(Minecraft game) {
      long now = System.nanoTime();
      Frame done = frame;
      done.end = millis(now);
      done.time = (long)((done.end - done.start) * 1.0E6);
      long allBuilt = BUILT.sum();
      long allCompiled = COMPILED.sum();
      done.sections = allBuilt - built;
      done.compiled = allCompiled - compiled;
      built = allBuilt;
      compiled = allCompiled;
      if (game.level == null) {
         worldStart = 0L;
      } else if (worldStart == 0L) {
         worldStart = now;
      }

      done.second = worldStart == 0L ? 0.0 : (now - worldStart) / 1.0E9;
      // Behind the pause menu and a reload the world is not drawn as usual.
      done.counts = done.second > SETTLING && skipped == 0 && !game.isPaused() && game.gui.overlay() == null;
      skipped = Math.max(0, skipped - 1);
      slot = (slot + 1) % FRAMES.length;
      Frame next = FRAMES[slot];
      if (marks != null) {
         marks.read(next, slot);
      }

      if (next.counts) {
         summary.add(next);
      }

      next.clear();
      next.start = done.end;
      sections.next(now, next.processor);
      frame = next;
      group = null;
      cardPass = NOTHING;
      if (card.equals("off")) {
         openCard();
      }

      if (marks != null) {
         marks.mark(frame, slot, NOTHING, false, encoder()::writeTimestamp);
      }

      if (game.level == null && summary.count() > 0L) {
         handOut(game, summary.count() >= FEWEST, false);
      } else if (now - lastLook > 50000000L) {
         lastLook = now;
         Path wish = game.gameDirectory.toPath().resolve("uranium-timers.now");
         if (Files.exists(wish)) {
            try {
               Files.delete(wish);
            } catch (IOException e) {
               throw new IllegalStateException("uranium-timers.now can't be deleted", e);
            }

            handOut(game, true, false);
         }
      }
   }

   private static void openCard() {
      GpuDevice device = RenderSystem.getDevice();
      DeviceInfo info = device.getDeviceInfo();
      int bits = validBits();
      if (bits == 0 || !(info.timestampPeriod() > 0.0F)) {
         card = "none, this graphics card has no clock for it";
      } else {
         try {
            marks = new CardMarks(device.createTimestampQueryPool(CardMarks.size()), info.timestampPeriod(), bits, WAITING_WINDOW);
            card = "on, one tick is " + info.timestampPeriod() + " ns, " + bits + " bits";
         } catch (RuntimeException e) {
            card = "none, the driver refused";
            Uranium.LOGGER.warn("No pass timers on the graphics card, only on the processor", e);
         }
      }

      Uranium.LOGGER.info("Pass timers of the graphics card: {}", card);
   }

   /** OpenGL has no such number, its times have 64 bits. */
   static int validBits() {
      VulkanDevice device = VulkanAccess.device();
      if (device == null) {
         return 64;
      }

      try (MemoryStack stack = MemoryStack.stackPush()) {
         IntBuffer count = stack.callocInt(1);
         VK12.vkGetPhysicalDeviceQueueFamilyProperties(device.vkDevice().getPhysicalDevice(), count, null);
         VkQueueFamilyProperties.Buffer families = VkQueueFamilyProperties.calloc(count.get(0), stack);
         VK12.vkGetPhysicalDeviceQueueFamilyProperties(device.vkDevice().getPhysicalDevice(), count, families);
         return families.get(device.graphicsQueue().queueFamilyIndex()).timestampValidBits();
      }
   }

   private static void stop(RuntimeException e) {
      broken = true;
      Uranium.LOGGER.error("The pass timers failed and are off until the next start", e);
   }

   /** When the game closes, while the graphics card is still there. */
   public static void close() {
      if (isOurs()) {
         if (summary.count() > 0L) {
            handOut(Minecraft.getInstance(), true, true);
         }

         if (marks != null) {
            marks.close();
            marks = null;
         }

         broken = true;
      }
   }

   // ---- the files

   private static void handOut(Minecraft game, boolean write, boolean now) {
      Summary done = summary;
      summary = new Summary(PROCESSOR, CARD);
      // The frame that wrote is not one of the game's.
      skipped = 2;
      List<Garbage.Run> garbage = Garbage.runs();
      Garbage.forget();
      if (write) {
         String header = header(game);
         Path folder = game.gameDirectory.toPath().resolve("uranium-timers");
         Runnable work = () -> write(folder, done, header, garbage);
         if (now) {
            work.run();
         } else {
            Util.ioPool().execute(work);
         }
      }
   }

   private static void write(Path folder, Summary done, String header, List<Garbage.Run> garbage) {
      try {
         Files.createDirectories(folder);
         String name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss"));
         Path passes = folder.resolve(name + "-passes.csv");

         for (int i = 2; Files.exists(passes); i++) {
            passes = folder.resolve(name + "-" + i + "-passes.csv");
         }

         Files.writeString(passes, done.passes(header), StandardCharsets.UTF_8);
         Files.writeString(folder.resolve(passes.getFileName().toString().replace("-passes.csv", "-ticks.csv")), done.ticks(header), StandardCharsets.UTF_8);
         Path slowest = folder.resolve(passes.getFileName().toString().replace("-passes.csv", "-slowest.csv"));
         Files.writeString(slowest, done.slowest(header, garbage), StandardCharsets.UTF_8);
         Uranium.LOGGER.info("Pass timers of {} frames: {}", done.count(), passes.getFileName());
      } catch (IOException | RuntimeException e) {
         Uranium.LOGGER.warn("Could not write the pass timers", e);
      }
   }

   private static String header(Minecraft game) {
      DeviceInfo info = RenderSystem.getDevice().getDeviceInfo();
      Options options = game.options;
      ModuleStates states = UraniumMixinPlugin.states();
      Choices choices = states.choices();
      FabricLoader loader = FabricLoader.getInstance();
      String version = loader.getModContainer(Uranium.ID).map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("?");
      String mods = loader.getAllMods()
         .stream()
         .filter(mod -> mod.getContainingMod().isEmpty())
         .map(mod -> mod.getMetadata().getId())
         .filter(id -> !List.of("java", "minecraft", "fabricloader", Uranium.ID).contains(id))
         .sorted()
         .collect(Collectors.joining(" "));
      return String.format(
         Locale.ROOT,
         "# Uranium %s, Minecraft %s, %s, Java %s\n# Card: %s, %s, driver %s, %s. Times on the card: %s\n"
            + "# Picture: %d x %d, render distance %d, V-Sync %s, at most %d frames per second, improved transparency %s\n"
            + "# Distant land %s\n# Parts on: %s\n# Parts off: %s\n# Other mods: %s\n",
         version,
         SharedConstants.getCurrentVersion().name(),
         System.getProperty("os.name"),
         System.getProperty("java.version"),
         line(info.name()),
         line(info.vendorName()),
         line(info.driverInfo()),
         info.backendName(),
         card,
         game.getWindow().getWidth(),
         game.getWindow().getHeight(),
         options.getEffectiveRenderDistance(),
         onOff(options.enableVsync().get()),
         options.framerateLimit().get(),
         onOff(game.gameRenderer.useImprovedTransparency()),
         onOff(states.isOn("distant.land") && choices.get("distant", false)),
         parts(states, true),
         parts(states, false),
         mods.isEmpty() ? "none" : mods
      );
   }

   static String line(String text) {
      return text.replaceAll("\\s+", " ").strip();
   }

   private static String onOff(boolean on) {
      return on ? "on" : "off";
   }

   private static String parts(ModuleStates states, boolean on) {
      String parts = Modules.all().stream().map(Module::id).filter(id -> states.isOn(id) == on).collect(Collectors.joining(" "));
      return parts.isEmpty() ? "none" : parts;
   }
}
