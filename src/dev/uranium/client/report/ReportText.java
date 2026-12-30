package dev.uranium.client.report;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.DeviceInfo;
import dev.uranium.Uranium;
import dev.uranium.client.developer.Conditions;
import dev.uranium.client.developer.Overlay;
import dev.uranium.client.distant.DistantLand;
import dev.uranium.client.javacheck.JavaFacts;
import dev.uranium.client.distant.Range;
import dev.uranium.client.vertex.CardCorners;
import dev.uranium.client.view.SmoothEdges;
import dev.uranium.client.view.Zoom;
import dev.uranium.mixin.UraniumMixinPlugin;
import dev.uranium.module.Module;
import dev.uranium.module.ModuleStates;
import dev.uranium.module.Modules;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

/** The text of a report, for the developer. Everything in it goes through Scrub at the end. */
final class ReportText {
   private static final int LOG_LINES = 200;
   private static final int LOG_BYTES = 1 << 20;
   private static final double MOB_AWAY = 256.0;

   private ReportText() {
   }

   /** On the render thread. What the game knows is read now, the log and the card's answer come later. */
   static CompletableFuture<String> of(Minecraft game) {
      Map<String, String> secrets = secrets(game);
      Path log = game.gameDirectory.toPath().resolve("logs").resolve("latest.log");
      Path properties = FabricLoader.getInstance().getConfigDir().resolve("uranium.properties");
      StringBuilder text = new StringBuilder(first(game.getSingleplayerServer() != null));
      section(text, "Versions", versions());
      section(text, "Java", JavaFacts.ask().report());
      section(text, "Card and window", card(game));
      section(text, "Place", place(game));
      section(text, "Settings of the picture", settings());
      section(text, "Far land", land());
      String crosshair = crosshair(game);
      Vec3 eye = game.gameRenderer.mainCamera().position();
      return DistantLand.lookAlong(eye, new Vec3(game.gameRenderer.mainCamera().forwardVector())).handle((seen, error) -> {
         if (error != null) {
            Uranium.LOGGER.warn("Could not look up what far land draws", error);
         }

         return seen == null ? "could not be read back" : seen;
      }).thenApplyAsync(seen -> {
         section(text, "At the crosshair", crosshair + "Far land there: " + seen + "\n");
         section(text, "Parts of Uranium", parts());
         section(text, "uranium.properties", properties(properties));
         section(text, "Resource packs, the last one wins", secrets.remove("\0packs"));
         section(text, "Mods", mods());
         Scrub scrub = new Scrub(secrets);
         return scrub.clean(text.toString()) + "\n== The last " + LOG_LINES + " lines of the log, without chat ==\n" + log(scrub, log) + "\n";
      }, Util.ioPool());
   }

   /** Strangers post these files where everybody can read them. So the first lines say what is in there. */
   static String first(boolean ownWorld) {
      return "Uranium report. Made with the report key, only saved on this computer and never sent.\n\nBEFORE YOU POST IT: this text says exactly where you were"
         + (ownWorld ? ", and it holds the seed of this world" : "")
         + ".\nWhoever plays in the same world can find your base with that. We need it to look for faults in far land, but you can take it out:\n"
         + (ownWorld ? "the seed stands under \"Place\", " : "")
         + "places stand under \"Place\", \"Far land\" and \"At the crosshair\", and the log can hold some.\n"
         + "A picture with F3 shows the place too. Look at the pictures for names on signs, on pets or from other mods.\n"
         + "Names of players, accounts, addresses of servers, folders of yours and chat are left out where Uranium knows them.\n";
   }

   private static void section(StringBuilder text, String name, String lines) {
      text.append("\n== ").append(name).append(" ==\n").append(lines);
   }

   /** What must not be in it and is known by its value. */
   private static Map<String, String> secrets(Minecraft game) {
      Map<String, String> secrets = new LinkedHashMap<>();
      User user = game.getUser();
      put(secrets, System.getProperty("user.name"), "<user>");
      put(secrets, System.getProperty("user.home"), "~");
      put(secrets, String.valueOf(System.getProperty("user.home")).replace('\\', '/'), "~");
      // Windows and most Linux shells know what the computer is called, and people give it their name
      put(secrets, System.getenv("COMPUTERNAME"), "<user>");
      put(secrets, System.getenv("HOSTNAME"), "<user>");
      put(secrets, hostname(), "<user>");
      IntegratedServer server = game.getSingleplayerServer();
      if (server != null) {
         // a short name would be found in half of the text
         String name = server.getWorldData().getLevelName();
         put(secrets, name.length() < 4 ? null : name, "<world>");
      }

      if (game.getConnection() != null) {
         for (PlayerInfo player : game.getConnection().getOnlinePlayers()) {
            put(secrets, player.getProfile().name(), "<player>");
            putId(secrets, player.getProfile().id());
         }
      }

      ServerList list = new ServerList(game);
      list.load();

      for (int i = 0; i < list.size(); i++) {
         putServer(secrets, list.get(i));
      }

      putServer(secrets, game.getCurrentServer());
      put(secrets, user.getName(), "<player>");
      putId(secrets, user.getProfileId());
      put(secrets, user.getSessionId(), "<token>");
      // offline it is a 0, and every 0 would go
      if (user.getAccessToken().length() >= 8) {
         put(secrets, user.getAccessToken(), "<token>");
      }

      user.getXuid().filter(id -> id.length() >= 8).ifPresent(id -> put(secrets, id, "<id>"));
      user.getClientId().filter(id -> id.length() >= 8).ifPresent(id -> put(secrets, id, "<id>"));
      PackRepository packs = game.getResourcePackRepository();
      // read here on the game's own thread, taken out again before anything is replaced
      secrets.put("\0packs", packs.getSelectedPacks().stream().map(pack -> pack.getId() + "\n").collect(Collectors.joining()));
      return secrets;
   }

   /** Few shells of Linux hand it on. */
   private static String hostname() {
      try {
         Path file = Path.of("/etc/hostname");
         return Files.isRegularFile(file) ? Files.readString(file).strip() : null;
      } catch (IOException | RuntimeException e) {
         return null;
      }
   }

   private static void put(Map<String, String> secrets, String secret, String instead) {
      if (secret != null && !secret.isBlank()) {
         secrets.put(secret, instead);
      }
   }

   private static void putId(Map<String, String> secrets, UUID id) {
      if (id != null) {
         put(secrets, id.toString(), "<id>");
         put(secrets, id.toString().replace("-", ""), "<id>");
      }
   }

   private static void putServer(Map<String, String> secrets, ServerData server) {
      if (server != null) {
         put(secrets, server.ip, "<server>");
         int port = server.ip.lastIndexOf(':');
         if (port > 0 && server.ip.indexOf(':') == port) {
            put(secrets, server.ip.substring(0, port), "<server>");
         }

         put(secrets, server.name, "<server>");
      }
   }

   private static String version(String mod) {
      return FabricLoader.getInstance().getModContainer(mod).map(found -> found.getMetadata().getVersion().getFriendlyString()).orElse("?");
   }

   private static String versions() {
      String commit = "not known";

      try (InputStream in = ReportText.class.getResourceAsStream("/uranium/commit.txt")) {
         if (in != null) {
            commit = new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
         }
      } catch (IOException e) {
         Uranium.LOGGER.debug("No commit in the jar", e);
      }

      return "Uranium " + version(Uranium.ID) + ", commit " + commit + "\nMinecraft " + SharedConstants.getCurrentVersion().name() + ", Fabric Loader " + version("fabricloader")
         + "\nJava " + System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + "), " + System.getProperty("os.name") + " "
         + System.getProperty("os.version") + " " + System.getProperty("os.arch") + "\n" + Runtime.getRuntime().availableProcessors() + " threads, "
         + (Runtime.getRuntime().maxMemory() >> 20) + " MB for Java\n";
   }

   private static String card(Minecraft game) {
      DeviceInfo info = RenderSystem.getDevice().getDeviceInfo();
      Window window = game.getWindow();
      return info.name() + ", " + info.vendorName() + "\nDriver " + info.driverInfo() + ", " + info.backendName() + "\nWindow " + window.getWidth() + " x "
         + window.getHeight() + ", render distance " + game.options.renderDistance().get() + " (" + game.options.getEffectiveRenderDistance() + " in use), V-Sync "
         + game.options.enableVsync().get() + ", at most " + game.options.framerateLimit().get() + " FPS\n" + game.getFps() + " FPS in the last second\n";
   }

   private static String place(Minecraft game) {
      ClientLevel level = game.level;
      var camera = game.gameRenderer.mainCamera();
      Vec3 eye = camera.position();
      StringBuilder text = new StringBuilder();
      text.append(String.format(Locale.ROOT, "Camera %.3f %.3f %.3f, turned %.2f, down %.2f, %s%n", eye.x, eye.y, eye.z, camera.yRot(), camera.xRot(), game.options.getCameraType()));
      text.append(String.format(Locale.ROOT, "FOV %d, zoom %.2f times%n", game.options.fov().get(), Zoom.times()));
      text.append(level.dimension().identifier()).append(", height ").append(level.getMinY()).append(" to ").append(level.getMaxY());
      text.append(", biome ").append(level.getBiome(game.gameRenderer.mainCamera().blockPosition()).getRegisteredName()).append('\n');
      IntegratedServer server = game.getSingleplayerServer();
      text.append(server == null ? "On a server, so without the seed\n" : "A world of this computer, seed " + server.overworld().getSeed() + "\n");
      return text.toString();
   }

   private static String settings() {
      return "Smooth Edges: " + SmoothEdges.report() + "\nLOD Settings: " + Conditions.different(Conditions.land()) + "\n";
   }

   private static String land() {
      if (!DistantLand.isOn()) {
         return "off\n" + corners();
      }

      return "to " + Range.blocks() + " blocks\n" + String.join("\n", Overlay.landNumbers()) + "\n" + Conditions.stand(DistantLand.stand()) + "\n" + DistantLand.report()
         + "\nWorked out by: " + DistantLand.worker() + "\n" + corners();
   }

   private static String corners() {
      return "Corners of mobs: " + CardCorners.worker() + "\n";
   }

   private static String crosshair(Minecraft game) {
      var camera = game.gameRenderer.mainCamera();
      Entity viewer = game.getCameraEntity();
      Vec3 eye = camera.position();
      Vec3 way = new Vec3(camera.forwardVector());
      double away = Math.max(64, game.options.getEffectiveRenderDistance() * 16);
      BlockHitResult block = game.level.clip(new ClipContext(eye, eye.add(way.scale(away)), ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, viewer));
      boolean hits = block.getType() == Type.BLOCK;
      double reach = Math.min(MOB_AWAY, hits ? block.getLocation().distanceTo(eye) : away);
      Vec3 end = eye.add(way.scale(reach));
      EntityHitResult mob = ProjectileUtil.getEntityHitResult(
         viewer, eye, end, new AABB(eye, end).inflate(1.0), entity -> !entity.isSpectator() && entity != viewer, reach * reach
      );
      StringBuilder text = new StringBuilder();
      if (mob != null) {
         Entity entity = mob.getEntity();
         text.append("Mob: ").append(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))
            .append(String.format(Locale.ROOT, ", %.1f blocks away at %.2f %.2f %.2f", entity.position().distanceTo(eye), entity.getX(), entity.getY(), entity.getZ()))
            .append(". Its corners: ").append(CardCorners.worker()).append('\n');
      } else {
         text.append("Mob: none\n");
      }

      if (hits) {
         text.append("Real block: ").append(game.level.getBlockState(block.getBlockPos())).append(" at ").append(block.getBlockPos().toShortString())
            .append(String.format(Locale.ROOT, ", %.1f blocks away, side %s%n", block.getLocation().distanceTo(eye), block.getDirection()));
      } else {
         text.append("Real block: none within ").append((int)away).append(" blocks\n");
      }

      return text.toString();
   }

   private static String parts() {
      ModuleStates states = UraniumMixinPlugin.states();
      StringBuilder text = new StringBuilder();

      for (Module module : Modules.all()) {
         ModuleStates.State state = states.get(module.id());
         text.append(state.on() ? "on   " : "off  ").append(module.id()).append("  ").append(switch (state.reason()) {
            case DEFAULT -> state.on() ? "by default" : "by default, not measured yet or for testing";
            case PLAYER -> "uranium.properties says so";
            case OTHER_MOD -> state.otherMod() + " already does it";
            case OVERLAP -> state.otherMod() + " changes the same place";
            case FAILED -> "did not work with these mods before";
            case NOTHING_TO_DO -> state.otherMod() + " isn't there";
            case MASTER_SWITCH -> "all of Uranium is off";
         }).append('\n');
      }

      return text.toString();
   }

   private static String properties(Path file) {
      try {
         String lines = Files.exists(file) ? Files.readAllLines(file).stream().filter(line -> !line.isBlank() && !line.startsWith("#")).map(line -> line + "\n").collect(Collectors.joining()) : "";
         return lines.isEmpty() ? "no lines\n" : lines;
      } catch (IOException e) {
         return "could not be read\n";
      }
   }

   private static String mods() {
      return FabricLoader.getInstance()
         .getAllMods()
         .stream()
         .filter(mod -> mod.getContainingMod().isEmpty())
         .map(mod -> mod.getMetadata().getId() + " " + mod.getMetadata().getVersion().getFriendlyString() + "\n")
         .sorted()
         .collect(Collectors.joining());
   }

   /** Only the end of it is read, a log can be very long. */
   private static String log(Scrub scrub, Path file) {
      try (RandomAccessFile log = new RandomAccessFile(file.toFile(), "r")) {
         byte[] bytes = new byte[(int)Math.min(LOG_BYTES, log.length())];
         log.seek(log.length() - bytes.length);
         log.readFully(bytes);
         return scrub.log(Arrays.asList(new String(bytes, StandardCharsets.UTF_8).split("\\R")), LOG_LINES);
      } catch (IOException e) {
         return "logs/latest.log could not be read";
      }
   }
}
