package dev.uranium.client.hud;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.GpuDevice;
import dev.uranium.compat.Additions;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.ClientBrandRetriever;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugCustomRenderer;
import net.minecraft.client.gui.components.debug.DebugEntrySystemSpecs;
import net.minecraft.client.gui.components.debug.DebugEntryVersion;
import net.minecraft.client.gui.components.debug.DebugFact;
import net.minecraft.client.gui.components.debug.DebugGroup;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.lwjgl.sdl.SDLKeyboard;

/**
 * view.debug_text: lines of F3 that can't change are asked once: the version, and the computer for as long as the window and the card are the same.
 * The keys in the help are named anew when a key, the keyboard's layout or the language is another one. Only the game's own entries, and only if no
 * other mod has changed them: whatever another mod shows is asked in every frame, as in the game.
 */
public final class SteadyLines {
   private static final Map<DebugScreenEntry, Kept> KEPT = new HashMap<>();
   private static final Map<Keys, String> NAMES = new HashMap<>();
   private static boolean resting;
   private static @Nullable Boolean entriesAreTheGames;
   private static @Nullable Boolean keysAreTheGames;
   private static @Nullable Language language;

   private SteadyLines() {
   }

   /** Only between two frames. */
   public static void use(boolean on) {
      resting = !on;
      KEPT.clear();
      NAMES.clear();
   }

   /** False: the game has to ask this entry itself. */
   public static boolean show(DebugScreenEntry entry, DebugScreenDisplayer displayer, Consumer<DebugScreenDisplayer> ask) {
      if (resting || entry.getClass() != DebugEntryVersion.class && entry.getClass() != DebugEntrySystemSpecs.class || !entriesAreTheGames()) {
         return false;
      }

      Computer computer = entry.getClass() == DebugEntrySystemSpecs.class ? Computer.now() : null;
      Kept kept = KEPT.get(entry);
      if (kept == null || !java.util.Objects.equals(kept.computer, computer)) {
         kept = new Kept(computer);
         ask.accept(kept);
         KEPT.put(entry, kept);
      }

      kept.lines.forEach(line -> line.accept(displayer));
      return true;
   }

   public static String key(KeyMapping modifier, KeyMapping key, Supplier<String> ask) {
      if (resting || !keysAreTheGames()) {
         return ask.get();
      }

      Language now = Language.getInstance();
      if (language != now) {
         language = now;
         NAMES.clear();
      }

      return NAMES.computeIfAbsent(new Keys(modifier.saveString(), code(modifier), key.saveString(), code(key)), keys -> ask.get());
   }

   /** What the keyboard's layout says for this key: its name comes from that alone. */
   private static int code(KeyMapping mapping) {
      InputConstants.Key key = InputConstants.getKey(mapping.saveString());
      return key.getType() == InputConstants.Type.KEYBOARD ? SDLKeyboard.SDL_GetKeyFromScancode(key.getValue(), (short)0, false) : 0;
   }

   private static boolean entriesAreTheGames() {
      if (entriesAreTheGames == null) {
         entriesAreTheGames = !Additions.byOthers(DebugEntryVersion.class) && !Additions.byOthers(DebugEntrySystemSpecs.class) && !Additions.byOthers(ClientBrandRetriever.class);
      }

      return entriesAreTheGames;
   }

   private static boolean keysAreTheGames() {
      if (keysAreTheGames == null) {
         keysAreTheGames = !Additions.byOthers(KeyMapping.class) && !Additions.byOthers(InputConstants.Key.class) && !Additions.byOthers(InputConstants.Type.class);
      }

      return keysAreTheGames;
   }

   /** Everything the lines about the computer are made of. */
   private record Computer(int width, int height, int screenWidth, int screenHeight, float density, GpuDevice device, boolean dxgi, @Nullable String java) {
      static Computer now() {
         Minecraft game = Minecraft.getInstance();
         Window window = game.getWindow();
         return new Computer(
            window.getWidth(),
            window.getHeight(),
            window.getScreenWidth(),
            window.getScreenHeight(),
            window.getPixelDensity(),
            RenderSystem.getDevice(),
            Util.getPlatform() == Util.OS.WINDOWS && game.windowSurface().isDXGI(),
            System.getProperty("java.version")
         );
      }
   }

   private record Keys(String modifier, int modifierCode, String key, int keyCode) {
   }

   private static final class Kept implements DebugScreenDisplayer {
      private final @Nullable Computer computer;
      private final List<Consumer<DebugScreenDisplayer>> lines = new ArrayList<>();

      Kept(@Nullable Computer computer) {
         this.computer = computer;
      }

      @Override
      public void addPriorityLine(String line) {
         this.lines.add(displayer -> displayer.addPriorityLine(line));
      }

      @Override
      public void addToGroup(DebugGroup group, Collection<String> lines) {
         List<String> copy = List.copyOf(lines);
         this.lines.add(displayer -> displayer.addToGroup(group, copy));
      }

      @Override
      public void addToGroup(DebugGroup group, String line) {
         this.lines.add(displayer -> displayer.addToGroup(group, line));
      }

      @Override
      public void addFactToGroup(DebugGroup group, String name, Consumer<DebugFact> builder) {
         DebugFact fact = new DebugFact();
         builder.accept(fact);
         Component value = fact.result();
         this.lines.add(displayer -> displayer.addFactToGroup(group, name, again -> again.text(value)));
      }

      @Override
      public void addToGroup(DebugGroup group, DebugCustomRenderer renderer) {
         this.lines.add(displayer -> displayer.addToGroup(group, renderer));
      }
   }
}
