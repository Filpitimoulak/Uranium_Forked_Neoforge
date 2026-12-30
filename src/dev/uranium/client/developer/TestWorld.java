package dev.uranium.client.developer;

import dev.uranium.Uranium;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.LevelSettings.DifficultySettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class TestWorld {
   private static final String NAME = "Uranium Test World";
   private static final String MARK = "uranium-test-world.txt";
   private static final long SEED = 92235L;
   private static final double LONGEST_LOADING = 180.0;
   private static final double SECONDS_TO_BUILD = 1.0;

   private TestWorld() {
   }

   public static boolean isOpen() {
      IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
      return server != null && isOwn(server);
   }

   /** The mark alone proves nothing: an older version could leave it in a world of the player. */
   static boolean isOwn(IntegratedServer server) {
      Path folder = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
      return folder.getFileName().toString().matches("Uranium Test World( \\d+)?")
         && Files.exists(folder.resolve("uranium-test-world.txt"))
         && server.getWorldGenSettings().options().seed() == 92235L;
   }

   static boolean isReady() {
      Minecraft minecraft = Minecraft.getInstance();
      return minecraft.level != null
         && minecraft.player != null
         && minecraft.gui.screen() == null
         && minecraft.gui.overlay() == null
         && minecraft.getSingleplayerServer() != null;
   }

   static List<Step> open() {
      if (isOpen()) {
         return List.of(Step.run(() -> Minecraft.getInstance().gui.setScreen(null)), Director.enter(), rules());
      }

      Minecraft minecraft = Minecraft.getInstance();
      List<Step> steps = new ArrayList<>();
      if (minecraft.level != null) {
         steps.add(Step.run(() -> minecraft.schedule(() -> minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE))));
         steps.add(Step.require(180.0, () -> minecraft.level == null && minecraft.getSingleplayerServer() == null && minecraft.gui.screen() != null));
      }

      steps.add(Step.run(() -> minecraft.schedule(TestWorld::load)));
      steps.add(Step.require(180.0, () -> {
         if ((minecraft.level != null || minecraft.getSingleplayerServer() != null) && !isOpen()) {
            Director.stop();
            return false;
         }

         return isReady();
      }));
      steps.add(Director.enter());
      steps.add(rules());
      return steps;
   }

   private static Step rules() {
      return Step.commands(
         "gamerule spawn_mobs false",
         "gamerule advance_time false",
         "gamerule advance_weather false",
         "gamerule random_tick_speed 0",
         "gamerule fire_spread_radius_around_player 0",
         "gamerule max_entity_cramming 0",
         "time set 6000",
         "weather clear"
      );
   }

   private static void load() {
      Minecraft minecraft = Minecraft.getInstance();
      Path saves = minecraft.getLevelSource().getBaseDir();
      String name = "Uranium Test World";

      for (int i = 2; Files.exists(saves.resolve(name)); i++) {
         if (Files.exists(saves.resolve(name).resolve("uranium-test-world.txt")) && Files.exists(saves.resolve(name).resolve("level.dat"))) {
            minecraft.createWorldOpenFlows().openWorld(name, () -> {
               Director.stop();
               minecraft.gui.setScreen(new TitleScreen());
            });
            return;
         }

         name = "Uranium Test World " + i;
      }

      try {
         Files.createDirectories(saves.resolve(name));
         Files.writeString(
            saves.resolve(name).resolve("uranium-test-world.txt"),
            "Uranium's developer menu has made this world and uses it for its scenes. It can be deleted at any time.\n"
         );
      } catch (IOException e) {
         Uranium.LOGGER.error("Could not mark the test world", e);
         Director.stop();
         minecraft.gui.setScreen(new TitleScreen());
         return;
      }

      minecraft.createWorldOpenFlows()
         .createFreshLevel(
            name,
            new LevelSettings(
               "Uranium Test World", GameType.CREATIVE, new DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT
            ),
            new WorldOptions(92235L, true, false),
            WorldPresets::createNormalWorldDimensions,
            new TitleScreen()
         );
   }

   private static boolean isLoaded(ClientLevel level, BlockPos place) {
      return level.getChunkSource()
            .getChunk(SectionPos.blockToSectionCoord(place.getX()), SectionPos.blockToSectionCoord(place.getZ()), ChunkStatus.FULL, false)
         != null;
   }

   static boolean isSettled() {
      Minecraft minecraft = Minecraft.getInstance();
      return isReady() && isLoaded(minecraft.level, minecraft.player.blockPosition()) && minecraft.levelRenderer.hasRenderedAllSections();
   }

   static Step build(final Buildings building) {
      return new Step() {
         private @Nullable Step work;
         private double again;

         @Override
         public boolean frame(double seconds) {
            ClientLevel level = Minecraft.getInstance().level;
            if (seconds > 180.0) {
               return true;
            }

            if (this.work != null) {
               if (this.work.frame(seconds)) {
                  this.work = null;
                  this.again = seconds + 1.0;
               }

               return false;
            } else if (level != null && TestWorld.isLoadedAround(level, building.proof())) {
               boolean stands = !level.getBlockState(building.proof()).isAir()
                  && (building != Buildings.LAWN || level.getBlockState(building.proof()).is(Blocks.SHROOMLIGHT));
               if (!stands && seconds >= this.again) {
                  this.work = Step.commands(building.commands());
               }

               return stands;
            } else {
               return false;
            }
         }
      };
   }

   private static boolean isLoadedAround(ClientLevel level, BlockPos place) {
      int around = Math.min(4, Minecraft.getInstance().options.getEffectiveRenderDistance() - 2) * 16;

      for (int x = -around; x <= around; x += 16) {
         for (int z = -around; z <= around; z += 16) {
            if (!isLoaded(level, place.offset(x, 0, z))) {
               return false;
            }
         }
      }

      return true;
   }

   static List<Step> visit(TestScene scene) {
      Minecraft minecraft = Minecraft.getInstance();
      List<Step> steps = new ArrayList<>();
      String place = scene.x() + " " + scene.y() + " " + scene.z() + " " + scene.yaw() + " " + scene.pitch();
      steps.add(
         Step.commands("gamemode spectator @a", "time set " + scene.time(), "weather " + scene.weather(), "execute in " + scene.world() + " run tp @a " + place)
      );
      steps.add(
         Step.until(
            180.0,
            () -> isReady()
               && minecraft.level.dimension().identifier().toString().equals(scene.world())
               && minecraft.player.position().distanceTo(new Vec3(scene.x(), scene.y(), scene.z())) < 2.0
         )
      );
      Buildings building = Buildings.of(scene);
      if (building != null) {
         steps.add(build(building));
      }

      return steps;
   }
}
