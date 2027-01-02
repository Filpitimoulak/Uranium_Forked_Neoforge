package dev.uranium.client.distant;

import com.mojang.serialization.Dynamic;
import dev.uranium.Uranium;
import dev.uranium.distant.LandMatch;
import dev.uranium.distant.LandOrigin;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import org.jspecify.annotations.Nullable;

/**
 * The world that a dimension of a replay was recorded in. A replay doesn't say which one that was, but it has its chunks, and Uranium has kept what was seen of each world. So the first chunks of the replay
 * are compared with the explored land of all worlds and servers. A world of one's own also has its seed, and with it all land can be worked out as if one played there. Of a server there is what was explored.
 */
final class RecordedWorld {
   private static final int CHUNKS = 9;
   private static final int AROUND = 4;
   private static final int READS_PER_FRAME = 2;
   /** With a tiny render distance, or at the edge of what was recorded, there may never be that many. */
   private static final long MILLIS_FOR_ALL = 5000L;
   private static final String SETTINGS = "data/minecraft/world_gen_settings.dat";
   /** The last one. Jumping back in a replay opens the same dimension again. */
   private static @Nullable RecordedWorld last;
   private final WeakReference<IntegratedServer> server;
   private final ResourceKey<Level> dimension;
   private final List<LandMatch.Sample> samples = new ArrayList<>();
   private final LongOpenHashSet read = new LongOpenHashSet();
   private long since = -1L;
   private @Nullable CompletableFuture<@Nullable Found> search;

   /** origin: null if the land can't be worked out, and only what was explored is there. */
   record Found(Path folder, @Nullable LandOrigin origin) {
   }

   private record Place(Path folder, @Nullable Path save, String dimension) {
   }

   private RecordedWorld(IntegratedServer server, ResourceKey<Level> dimension) {
      this.server = new WeakReference<>(server);
      this.dimension = dimension;
   }

   static RecordedWorld of(IntegratedServer server, ResourceKey<Level> dimension) {
      RecordedWorld world = last;
      if (world == null || world.server.get() != server || !world.dimension.equals(dimension)) {
         world = new RecordedWorld(server, dimension);
         last = world;
      }

      return world;
   }

   static void forget() {
      last = null;
   }

   /** Once in each frame until it is true. From then on found says what came of it. */
   boolean isDecided(Minecraft minecraft, ClientLevel level, @Nullable ServerLevel real, int chunkX, int chunkZ) {
      if (this.search == null && this.collect(level, chunkX, chunkZ)) {
         Path game = minecraft.gameDirectory.toPath();
         Path saves = minecraft.getLevelSource().getBaseDir();
         HolderLookup.RegistryLookup<Biome> biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
         RegionStorageInfo info = new RegionStorageInfo("uranium", this.dimension, "land");
         this.search = CompletableFuture.supplyAsync(() -> this.find(game, saves, info, biomes, real), Util.backgroundExecutor()).exceptionally(e -> {
            Uranium.LOGGER.warn("Could not find out which world this replay was recorded in, so it has no distant land", e);
            return null;
         });
      }

      return this.search != null && this.search.isDone();
   }

   @Nullable Found found() {
      return this.search == null ? null : this.search.getNow(null);
   }

   /** Whether there are enough chunks. The ones closest to the camera come first. */
   private boolean collect(ClientLevel level, int chunkX, int chunkZ) {
      int reads = READS_PER_FRAME;

      for (int ring = 0; ring <= AROUND && this.samples.size() < CHUNKS; ring++) {
         for (int x = -ring; x <= ring; x++) {
            for (int z = -ring; z <= ring; z++) {
               if (Math.max(Math.abs(x), Math.abs(z)) != ring || reads == 0 || this.samples.size() >= CHUNKS) {
                  continue;
               }

               LevelChunk chunk = level.getChunkSource().getChunk(chunkX + x, chunkZ + z, ChunkStatus.FULL, false);
               if (chunk != null && this.read.add(chunk.getPos().pack())) {
                  this.samples.add(LandMatch.read(chunk, level.getSeaLevel()));
                  reads--;
               }
            }
         }
      }

      long now = Util.getMillis();
      this.since = this.since < 0L && !this.samples.isEmpty() ? now : this.since;
      return this.samples.size() >= CHUNKS || !this.samples.isEmpty() && now - this.since >= MILLIS_FOR_ALL;
   }

   private @Nullable Found find(Path game, Path saves, RegionStorageInfo info, HolderLookup.RegistryLookup<Biome> biomes, @Nullable ServerLevel real) {
      if (!LandMatch.canTell(this.samples)) {
         Uranium.LOGGER.info("This replay begins on land that is the same in many worlds, so nobody can tell which one it was recorded in. It has no distant land");
         return null;
      }

      Place best = null;
      double most = 0.0;

      for (Place place : places(game, saves)) {
         try {
            double share = LandMatch.share(place.folder, info, biomes, this.samples);
            // A copied world is as good as the original. One's own worlds come first, because they have a seed.
            if (share > most) {
               most = share;
               best = place;
            }
         } catch (IOException | RuntimeException e) {
            Uranium.LOGGER.debug("Explored land in {} can't be compared", place.folder, e);
         }
      }

      if (best == null || most < LandMatch.SURE) {
         Uranium.LOGGER.info("None of the worlds and servers explored with Uranium is the one this replay was recorded in (the closest has {} % of its ground). It has no distant land", Math.round(100.0 * most));
         return null;
      }

      LandOrigin origin = best.save == null || real == null ? null : origin(best, real);
      Uranium.LOGGER.info("This replay was recorded in {} ({} % of the ground is the same). Distant land shows {}", best.save == null ? "a server" : "the world " + best.save.getFileName(),
         Math.round(100.0 * most), origin == null ? "what was explored there" : "all of it");
      return new Found(best.folder, origin);
   }

   /** All folders of explored land that belong to a world in saves or to a server. Others are left over from a world that is gone. */
   private static List<Place> places(Path game, Path saves) {
      List<Place> places = new ArrayList<>();

      for (Path save : folders(saves)) {
         CompoundTag settings = settings(save);
         if (settings != null && settings.contains("seed")) {
            long seed = BiomeManager.obfuscateSeed(settings.getLongOr("seed", 0L));

            for (String dimension : settings.getCompoundOrEmpty("dimensions").keySet()) {
               places.add(new Place(LandFolders.worldDimension(game, save.getFileName().toString(), seed, dimension), save, dimension));
            }
         }
      }

      // server/<address>/<dimension>/<number>, see KnownLand
      for (Path address : folders(LandFolders.servers(game))) {
         for (Path dimension : folders(address)) {
            folders(dimension).forEach(folder -> places.add(new Place(folder, null, "")));
         }
      }

      return places;
   }

   private static List<Path> folders(Path in) {
      if (!Files.isDirectory(in)) {
         return List.of();
      }

      try (Stream<Path> all = Files.list(in)) {
         return all.filter(Files::isDirectory).sorted().toList();
      } catch (IOException e) {
         Uranium.LOGGER.debug("Can't look into {}", in, e);
         return List.of();
      }
   }

   private static @Nullable CompoundTag settings(Path save) {
      Path file = save.resolve(SETTINGS);

      try {
         return Files.exists(file) ? NbtIo.readCompressed(file, NbtAccounter.defaultQuota()).getCompoundOrEmpty("data") : null;
      } catch (IOException | RuntimeException e) {
         Uranium.LOGGER.debug("Can't read {}", file, e);
         return null;
      }
   }

   /** Null if the world needs data packs that the replay doesn't have, or has no land that can be worked out. */
   private static @Nullable LandOrigin origin(Place place, ServerLevel real) {
      try {
         CompoundTag tag = settings(place.save);
         WorldGenSettings settings = WorldGenSettings.CODEC.parse(new Dynamic<>(real.registryAccess().createSerializationContext(NbtOps.INSTANCE), tag)).getOrThrow();
         Identifier id = Identifier.parse(place.dimension);
         LevelStem stem = settings.dimensions().get(ResourceKey.create(Registries.LEVEL_STEM, id)).orElse(null);
         if (stem == null || !(stem.generator() instanceof NoiseBasedChunkGenerator generator)) {
            return null;
         }

         if (stem.type().value().minY() != real.getMinY() || stem.type().value().height() != real.getHeight()) {
            Uranium.LOGGER.info("The replay has another height than the world {}, so only land that was explored there is shown", place.save.getFileName());
            return null;
         }

         return LandOrigin.of(real, ResourceKey.create(Registries.DIMENSION, id), generator, settings.options().seed(), settings.options().generateStructures());
      } catch (RuntimeException e) {
         Uranium.LOGGER.warn("The land of the world {} can't be worked out in a replay, so only what was explored there is shown: {}", place.save.getFileName(), e.toString());
         return null;
      }
   }
}
