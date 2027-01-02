package dev.uranium.client.distant;

import com.mojang.authlib.GameProfile;
import dev.uranium.Uranium;
import dev.uranium.distant.LandBuildings;
import dev.uranium.distant.LandOrigin;
import dev.uranium.distant.LandPlants;
import dev.uranium.distant.LandPrograms;
import dev.uranium.distant.LandSource;
import dev.uranium.distant.SlowGround;
import java.lang.ref.WeakReference;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer.SavedPosition;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.Util;
import net.minecraft.util.ProblemReporter.ScopedCollector;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.LevelData.RespawnData;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

record LandSeed(LandOrigin origin, LandSeed.@Nullable Start start, LandSource source, LandPlants plants, CompletableFuture<@Nullable LandPrograms> programs) {
   private static final boolean USE_CARD = !"false".equals(System.getProperty("uranium.distant.card"));
   private static volatile @Nullable LandSeed next;
   /** The world that the log was last told about, a world is asked for more than once. */
   private static volatile WeakReference<ServerLevel> told = new WeakReference<>(null);

   static void expect(ServerLevel level) {
      next = of(level, LandSeed.Start.of(level));
   }

   static @Nullable LandSeed next() {
      return next;
   }

   static void forget() {
      next = null;
   }

   static @Nullable LandSeed find(ServerLevel level) {
      LandSeed seed = next;
      next = null;
      return seed != null && seed.level() == level ? seed : of(level, null);
   }

   private static @Nullable LandSeed of(ServerLevel level, LandSeed.@Nullable Start start) {
      return level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator ? of(LandOrigin.of(level, generator), start) : null;
   }

   ServerLevel level() {
      return this.origin.level();
   }

   /** Null if its ground can't be worked out fast enough. */
   static @Nullable LandSeed of(LandOrigin origin, LandSeed.@Nullable Start start) {
      ServerLevel level = origin.level();
      NoiseBasedChunkGenerator generator = origin.generator();
      String mod = SlowGround.of(generator.generatorSettings().value().noiseRouter());
      if (mod != null) {
         if (told.get() != level) {
            told = new WeakReference<>(level);
            Uranium.LOGGER.info(
               "Distant land stays out of this world: {} works out its ground in whole tiles, which would take far too long. Only land you have already seen is shown.",
               mod
            );
         }

         return null;
      }

      LandBuildings var5 = new LandBuildings(origin);
      LandSource source = new LandSource(origin.random(), generator.generatorSettings().value(), generator.getBiomeSource(), var5);
      return new LandSeed(
         origin,
         start,
         source,
         new LandPlants(origin, var5),
         USE_CARD ? CompletableFuture.supplyAsync(source::programs, Util.backgroundExecutor()) : CompletableFuture.completedFuture(null)
      );
   }

   record Start(Vec3 eyes, float yaw, float pitch) {
      private static final double EYES = 1.62;

      static LandSeed.@Nullable Start of(ServerLevel level) {
         MinecraftServer server = level.getServer();
         RespawnData spawn = server.getWorldData().overworldData().getRespawnData();
         SavedPosition saved = SavedPosition.EMPTY;
         GameProfile player = server.getSingleplayerProfile();
         ScopedCollector problems = new ScopedCollector(Uranium.LOGGER);

         try {
            if (player != null) {
               saved = server.getPlayerList()
                  .loadPlayerData(new NameAndId(player))
                  .flatMap(tag -> TagValueInput.create(problems, level.registryAccess(), tag).read(SavedPosition.MAP_CODEC))
                  .orElse(saved);
            }
         } catch (Throwable var9) {
            try {
               problems.close();
            } catch (Throwable var8) {
               var9.addSuppressed(var8);
            }

            throw var9;
         }

         problems.close();
         if (saved.dimension().orElse(spawn.dimension()) != level.dimension()) {
            return null;
         }

         Vec2 angle = saved.rotation().orElse(new Vec2(spawn.yaw(), spawn.pitch()));
         return new LandSeed.Start(saved.position().orElse(Vec3.atBottomCenterOf(spawn.pos())).add(0.0, 1.62, 0.0), angle.x, angle.y);
      }
   }
}
