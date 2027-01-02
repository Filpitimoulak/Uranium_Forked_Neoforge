package dev.uranium.distant;

import dev.uranium.Uranium;
import dev.uranium.generation.trees.FixedTrees;
import dev.uranium.mixin.UraniumMixinPlugin;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.Beardifier.Rigid;
import net.minecraft.world.level.levelgen.GenerationStep.Decoration;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool.Projection;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.structures.OceanMonumentStructure;
import net.minecraft.world.level.levelgen.structure.structures.OceanRuinStructure;
import org.jspecify.annotations.Nullable;

public final class LandBuildings {
   private static final int RANGE = 8;
   private static final int BEARD = 12;
   private static final int REMEMBERED = 50000;
   public static final String NAME = "distant.exact_buildings";
   public static final boolean EXACT = UraniumMixinPlugin.states().isOn(NAME);
   private static final long MOST_BYTES = Math.clamp(Long.getLong("uranium.distant.buildings_mb", 32L), 1L, 1024L) << 20;
   /** Whether all threads share the buildings before they go on with the pieces around them. */
   private static final boolean FIRST = !"false".equals(System.getProperty("uranium.distant.buildings_first"));
   /** The coarsest pieces with buildings on them. With 3, two and a half times as many are worked out, and nobody sees them from that far away. */
   private static final int LAST_LEVEL = Math.clamp(Integer.getInteger("uranium.distant.buildings_level", 2), 2, 5);
   /** In the End buildings are few and stand high, and from the middle the outer islands are too far away for finer levels. */
   private static final boolean CITIES = UraniumMixinPlugin.states().isOn("distant.end_cities");
   private final ServerLevel level;
   private final LandOrigin origin;
   /** The game's own End. Its buildings go one level further, and come with the land at once instead of once all land is there. */
   private final boolean isEnd;
   private final NoiseBasedChunkGenerator generator;
   private final QuickGround ground;
   private final ChunkGeneratorStructureState state;
   private final List<LandBuildings.Kind> kinds = new ArrayList<>();
   private final List<LandBuildings.Spread> spreads = new ArrayList<>();
   private final Once<LandBuildings.Place, Optional<StructureStart>> starts = new Once<>(Optional.empty());
   private final Set<StructureStart> failed = ConcurrentHashMap.newKeySet();
   /** Whole buildings, the one that nobody has asked for the longest first. */
   private final Map<StructureStart, Blueprint> blueprints = new LinkedHashMap<>(16, 0.75F, true);
   /** Those that are being worked out. */
   private final Once<StructureStart, Blueprint> drawing = new Once<>(Blueprint.EMPTY);
   /** Those that pieces of land were made without, because land in the picture was still missing. The first ones asked for come first, which are mostly close. */
   private final Set<StructureStart> awaited = new LinkedHashSet<>();
   private long blueprintBytes;
   private int made;
   private long madeNanos;
   private long madeGrounds;
   private @Nullable LandSource source;
   private final Set<String> complained = ConcurrentHashMap.newKeySet();

   public LandBuildings(LandOrigin origin) {
      ServerLevel level = origin.level();
      this.level = level;
      this.origin = origin;
      this.generator = origin.generator();
      this.isEnd = CITIES && origin.dimension() == Level.END && OuterIslands.isGames(this.generator);
      this.ground = new QuickGround(this.generator, origin.random());
      this.state = origin.structures();
      if (origin.hasStructures()) {
         int index = 0;
         int buried = 0;

         // Below the ground, but they raise it and lie right under the roots.
         for (Structure structure : level.registryAccess().lookupOrThrow(Registries.STRUCTURE)) {
            if (structure.step() == Decoration.UNDERGROUND_STRUCTURES) {
               if (isBuried(structure)) {
                  this.kinds.add(new LandBuildings.Kind(structure, buried));
               }

               buried++;
            }
         }

         for (Structure structure : level.registryAccess().lookupOrThrow(Registries.STRUCTURE)) {
            if (structure.step() == Decoration.SURFACE_STRUCTURES) {
               this.kinds.add(new LandBuildings.Kind(structure, index++));
            }
         }

         for (Holder<StructureSet> set : this.state.possibleStructureSets()) {
            if (set.value().placement() instanceof RandomSpreadStructurePlacement placement
               && set.value().structures().stream().anyMatch(entry -> isVisible(entry.structure().value()))) {
               this.spreads.add(new LandBuildings.Spread(set.value(), placement));
            }
         }
      }
   }

   private static boolean isBuried(Structure structure) {
      return FixedTrees.isActive()
         && structure.step() == Decoration.UNDERGROUND_STRUCTURES
         && structure.terrainAdaptation() == TerrainAdjustment.BURY
         && structure instanceof JigsawStructure;
   }

   private static boolean isVisible(Structure structure) {
      return isBuried(structure) || structure.step() == Decoration.SURFACE_STRUCTURES && (EXACT || isDry(structure));
   }

   private static boolean isDry(Structure structure) {
      return !(structure instanceof OceanMonumentStructure) && !(structure instanceof OceanRuinStructure);
   }

   private List<StructureStart> find(int minX, int minZ, int maxX, int maxZ) {
      List<StructureStart> found = new ArrayList<>();

      for (int i = 0; i < this.spreads.size(); i++) {
         LandBuildings.Spread spread = this.spreads.get(i);
         int spacing = spread.placement.spacing();

         for (int x = Math.floorDiv((minX >> 4) - 8, spacing); x <= Math.floorDiv((maxX >> 4) + 8, spacing); x++) {
            for (int z = Math.floorDiv((minZ >> 4) - 8, spacing); z <= Math.floorDiv((maxZ >> 4) + 8, spacing); z++) {
               ChunkPos chunk = spread.placement.getPotentialStructureChunk(this.state.getLevelSeed(), x * spacing, z * spacing);
               if (chunk.x() >= (minX >> 4) - 8 && chunk.x() <= (maxX >> 4) + 8 && chunk.z() >= (minZ >> 4) - 8 && chunk.z() <= (maxZ >> 4) + 8) {
                  StructureStart start = this.start(i, chunk);
                  if (start != null && !this.failed.contains(start) && start.getBoundingBox().intersects(minX, minZ, maxX, maxZ)) {
                     found.add(start);
                  }
               }
            }
         }
      }

      if (found.size() > 1 && FixedTrees.isActive()) {
         inOrder(found, this.kinds.stream().map(LandBuildings.Kind::structure).toList());
      }

      return found;
   }

   /** As the real chunk builds them with fixed trees: kind by kind, and those of one kind by the chunk where they begin. */
   private static void inOrder(List<StructureStart> starts, List<Structure> kinds) {
      starts.sort(Comparator.<StructureStart>comparingInt(start -> kinds.indexOf(start.getStructure())).thenComparing(StructureStart::getChunkPos, FixedTrees::byStart));
   }

   private @Nullable StructureStart start(int spread, ChunkPos chunk) {
      if (this.starts.size() > 50000) {
         this.starts.clear();
      }

      return this.starts
         .get(
            new LandBuildings.Place(spread, chunk.x(), chunk.z()),
            place -> {
               LandBuildings.Spread kind = this.spreads.get(spread);

               try {
                  if (!kind.placement.isStructureChunk(this.state, chunk.x(), chunk.z())) {
                     return Optional.empty();
                  }

                  StructureStart start = this.generate(kind.set, chunk);
                  return start != null && isVisible(start.getStructure()) ? Optional.of(start) : Optional.empty();
               } catch (RuntimeException | LinkageError e) {
                  this.complain(kind.set.structures().getFirst().structure().getRegisteredName(), e);
                  return Optional.empty();
               }
            }
         )
         .orElse(null);
   }

   private @Nullable StructureStart generate(StructureSet set, ChunkPos chunk) {
      return set.tryGenerateStartInChunk(
         this.ground,
         this.level.registryAccess(),
         this.state,
         chunk,
         this.level,
         this.level.getServer().getStructureTemplateManager(),
         this.origin.dimension(),
         this.state.randomState().createClimateSampler(SamplerContext.builder().enableCaches().build())
      );
   }

   /** The same building once more, as nobody has touched it. */
   private StructureStart again(StructureStart known) {
      for (LandBuildings.Spread spread : this.spreads) {
         if (spread.set.structures().stream().anyMatch(entry -> entry.structure().value() == known.getStructure())) {
            ChunkPos chunk = known.getChunkPos();
            ChunkPos place = spread.placement.getPotentialStructureChunk(this.state.getLevelSeed(), chunk.x(), chunk.z());
            StructureStart start = place.equals(chunk) ? this.generate(spread.set, chunk) : null;
            if (start != null && start.getStructure() == known.getStructure()) {
               return start;
            }
         }
      }

      return known;
   }

   /** Waits for another thread that works out where a building stands, or the building itself. */
   boolean isWaiting(Thread thread) {
      return this.starts.isWaiting(thread) || this.drawing.isWaiting(thread);
   }

   boolean isMaking(Thread thread) {
      return this.starts.isMaking(thread) || this.drawing.isMaking(thread);
   }

   void leave(Thread thread) {
      this.starts.leave(thread);
      this.drawing.leave(thread);
   }

   private void complain(String kind, Throwable e) {
      if (this.complained.add(kind)) {
         Uranium.LOGGER.error("Could not work out a building on distant land ({} or one like it). It will be missing there", kind, e);
      }
   }

   LandLattice.@Nullable Beard beard(LandTile tile, int around) {
      int minX = tile.x - around - 12;
      int minZ = tile.z - around - 12;
      int maxX = tile.x + 32 * tile.step + around + 12;
      int maxZ = tile.z + 32 * tile.step + around + 12;
      List<Rigid> houses = new ArrayList<>();
      List<JigsawJunction> paths = new ArrayList<>();
      BoundingBox all = null;

      label73:
      for (StructureStart start : this.find(minX, minZ, maxX, maxZ)) {
         TerrainAdjustment change = start.getStructure().terrainAdaptation();
         if (change != TerrainAdjustment.NONE) {
            Iterator var13 = start.getPieces().iterator();

            while (true) {
               BoundingBox box;
               int depth;
               while (true) {
                  if (!var13.hasNext()) {
                     continue label73;
                  }

                  StructurePiece piece = (StructurePiece)var13.next();
                  box = piece.getBoundingBox();
                  if (box.intersects(minX, minZ, maxX, maxZ)) {
                     depth = 0;
                     if (!(piece instanceof PoolElementStructurePiece house)) {
                        break;
                     }

                     for (JigsawJunction path : house.getJunctions()) {
                        if (path.getSourceX() >= minX && path.getSourceX() <= maxX && path.getSourceZ() >= minZ && path.getSourceZ() <= maxZ) {
                           paths.add(path);
                           BoundingBox place = new BoundingBox(
                              path.getSourceX(), path.getSourceGroundY(), path.getSourceZ(), path.getSourceX(), path.getSourceGroundY(), path.getSourceZ()
                           );
                           all = all == null ? place : BoundingBox.encapsulating(all, place);
                        }
                     }

                     if (house.getElement().getProjection() == Projection.RIGID) {
                        depth = house.getGroundLevelDelta();
                        break;
                     }
                  }
               }

               houses.add(new Rigid(box, change, depth));
               all = all == null ? box : BoundingBox.encapsulating(all, box);
            }
         }
      }

      if (all == null) {
         return null;
      }

      BoundingBox reach = all.inflatedBy(12);
      return LandLattice.Beard.of(houses, paths, reach);
   }

   void standOn(LandSource source) {
      this.source = source;
   }

   /** In the End, towers stand higher than any ground can. */
   int top() {
      return EXACT ? this.level.getMaxY() + 1 : 0;
   }

   /** The buildings that reach this piece or what is close around it, null for the way without them. May need the place where this thread works out ground. */
   @Nullable List<Blueprint> standing(LandTile tile) {
      if (!EXACT || tile.quick || tile.level > (this.isEnd ? Math.max(LAST_LEVEL, LandBlocks.LAST_LEVEL + 1) : LAST_LEVEL)) {
         return null;
      }

      if (tile.level > LandBlocks.LAST_LEVEL && tile.isEarly && !this.isEnd) {
         tile.awaitsBuildings = this.mayStand(tile);
         return null;
      }

      int around = LandPlants.AROUND;
      int wide = 32 * tile.step;
      int maxX = tile.x + wide + around - 1;
      int maxZ = tile.z + wide + around - 1;
      if (tile.isEarly && !this.isEnd) {
         List<StructureStart> starts = this.find(tile.x - around, tile.z - around, maxX, maxZ);
         if (!this.isKnown(starts)) {
            tile.awaitsBuildings = true;
            if (FIRST) {
               synchronized (this.awaited) {
                  this.awaited.addAll(starts);
               }
            }

            return null;
         }
      }

      return this.standing(tile.x - around, tile.z - around, maxX, maxZ);
   }

   /** Whether this piece has to be worked out although all of it has been seen: from above alone nobody can tell a house from a box. */
   boolean isNeeded(LandTile tile) {
      return EXACT && tile.level <= LandBlocks.LAST_LEVEL && !this.find(tile.x, tile.z, tile.x + 32 * tile.step - 1, tile.z + 32 * tile.step - 1).isEmpty();
   }

   private boolean isKnown(List<StructureStart> starts) {
      synchronized (this.blueprints) {
         for (StructureStart start : starts) {
            if (!this.blueprints.containsKey(start) && !this.drawing.isDone(start)) {
               return false;
            }
         }
      }

      return true;
   }

   /** Whether a building that reaches this place isn't worked out yet. Then whoever needs it would have to wait for it. */
   boolean isLacking(int minX, int minZ, int maxX, int maxZ) {
      return EXACT && !this.isKnown(this.find(minX, minZ, maxX, maxZ));
   }

   /** Whether the numbers of the world allow a building here. That is quick, only the ground and its biome take long. */
   private boolean mayStand(LandTile tile) {
      int first = tile.x >> 4;
      int last = tile.x + 32 * tile.step - 1 >> 4;
      int firstZ = tile.z >> 4;
      int lastZ = tile.z + 32 * tile.step - 1 >> 4;

      for (LandBuildings.Spread spread : this.spreads) {
         int spacing = spread.placement.spacing();

         for (int x = Math.floorDiv(first, spacing); x <= Math.floorDiv(last, spacing); x++) {
            for (int z = Math.floorDiv(firstZ, spacing); z <= Math.floorDiv(lastZ, spacing); z++) {
               ChunkPos chunk = spread.placement.getPotentialStructureChunk(this.state.getLevelSeed(), x * spacing, z * spacing);
               if (chunk.x() >= first && chunk.x() <= last && chunk.z() >= firstZ && chunk.z() <= lastZ) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private List<Blueprint> standing(int minX, int minZ, int maxX, int maxZ) {
      List<Blueprint> found = new ArrayList<>();

      for (StructureStart start : this.find(minX, minZ, maxX, maxZ)) {
         Blueprint blueprint = this.blueprint(start);
         if (blueprint != Blueprint.EMPTY) {
            found.add(blueprint);
         }
      }

      return found;
   }

   private Blueprint blueprint(StructureStart start) {
      Blueprint known = this.known(start);
      if (known != null) {
         return known;
      }

      Blueprint blueprint = this.drawing.get(start, this::make);
      if (this.known(start) != null) {
         this.drawing.forget(start);
      }

      return blueprint;
   }

   /**
    * Works out the buildings that finished land still lacks, before any piece asks for them: then the threads share them. Otherwise all of them begin with the
    * pieces around the same building and wait for the one thread that has it. False if there is nothing left to begin.
    */
   boolean drawNext() {
      while (true) {
         StructureStart next;
         synchronized (this.awaited) {
            var all = this.awaited.iterator();
            if (!all.hasNext()) {
               return false;
            }

            next = all.next();
            all.remove();
         }

         if (this.known(next) == null && !this.drawing.isBegun(next)) {
            this.blueprint(next);
            return true;
         }
      }
   }

   private @Nullable Blueprint known(StructureStart start) {
      synchronized (this.blueprints) {
         return this.blueprints.get(start);
      }
   }

   private Blueprint make(StructureStart start) {
      Blueprint blueprint = this.known(start);
      if (blueprint != null) {
         // Another thread was done just now.
         return blueprint;
      }

      blueprint = Blueprint.EMPTY;

      try {
         blueprint = this.draw(start);
      } catch (RuntimeException | LinkageError | StackOverflowError e) {
         this.failed.add(start);
         this.complain(String.valueOf(this.level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getKey(start.getStructure())), e);
      }

      synchronized (this.blueprints) {
         this.blueprints.put(start, blueprint);
         this.blueprintBytes += blueprint.bytes();
         this.made++;
         this.madeNanos += blueprint.nanos;

         for (var all = this.blueprints.entrySet().iterator(); this.blueprintBytes > MOST_BYTES && all.hasNext(); ) {
            var oldest = all.next();
            if (oldest.getKey() != start) {
               this.blueprintBytes -= oldest.getValue().bytes();
               all.remove();
            }
         }
      }

      return blueprint;
   }

   /** Lets the game build all of it at once. Some pieces settle on the ground of the chunk that comes first, here always the one where the building starts. */
   private Blueprint draw(StructureStart known) {
      long begin = System.nanoTime();
      // Pieces of the known one may already have settled on the rough ground of an early piece of land.
      StructureStart start = this.again(known);
      BuildingWorld world = new BuildingWorld(this.origin, this.source);
      BoundingBox all = start.getBoundingBox();
      List<ChunkPos> chunks = new ArrayList<>();
      chunks.add(start.getChunkPos());

      for (int x = all.minX() >> 4; x <= all.maxX() >> 4; x++) {
         for (int z = all.minZ() >> 4; z <= all.maxZ() >> 4; z++) {
            ChunkPos chunk = new ChunkPos(x, z);
            if (!chunk.equals(start.getChunkPos())) {
               chunks.add(chunk);
            }
         }
      }

      int index = 0;

      for (LandBuildings.Kind kind : this.kinds) {
         index = kind.structure == start.getStructure() ? kind.index : index;
      }

      WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));

      for (ChunkPos chunk : chunks) {
         BoundingBox area = this.area(chunk);
         if (all.intersects(area)) {
            long seed = random.setDecorationSeed(this.origin.seed(), chunk.getMinBlockX(), chunk.getMinBlockZ());
            random.setFeatureSeed(seed, index, Decoration.SURFACE_STRUCTURES.ordinal());
            world.startChunk(chunk);
            start.placeInChunk(world, this.level.structureManager(), this.generator, random, area, chunk);
         }
      }

      world.startChunk(null);
      Blueprint blueprint = world.finish(begin);
      synchronized (this.blueprints) {
         this.madeGrounds += world.grounds();
      }

      return blueprint;
   }

   private BoundingBox area(ChunkPos chunk) {
      return new BoundingBox(
         chunk.getMinBlockX(), this.level.getMinY() + 1, chunk.getMinBlockZ(), chunk.getMaxBlockX(), this.level.getMaxY(), chunk.getMaxBlockZ()
      );
   }

   public String report() {
      if (!EXACT) {
         return "";
      }

      synchronized (this.blueprints) {
         return "; %d buildings, each %.1f ms and %.1f pieces of ground, kept %d with %.1f MB, waited %.1f s for them"
            .formatted(this.made, this.madeNanos / 1000000.0 / Math.max(1, this.made), (double)this.madeGrounds / Math.max(1, this.made), this.blueprints.size(), this.blueprintBytes / 1048576.0, this.drawing.waitedNanos() / 1.0E9);
      }
   }

   /** isEarly: without exact ones, each piece lets the game build its own part on its own ground, as without distant.exact_buildings. standing: the buildings of the piece that this world belongs to. Null if it has none of its own yet, then nothing else may be in work on this thread. */
   void build(PlantWorld world, @Nullable List<Blueprint> standing, boolean isEarly) {
      if (!EXACT || isEarly && standing == null) {
         this.build(world);
         return;
      }

      int maxX = world.minX() + world.size() - 1;
      int maxZ = world.minZ() + world.size() - 1;

      for (Blueprint blueprint : standing == null ? this.standing(world.minX(), world.minZ(), maxX, maxZ) : standing) {
         blueprint.each(world.minX(), world.minZ(), maxX, maxZ, world::build);
      }
   }

   private void build(PlantWorld world) {
      int size = world.size();
      List<StructureStart> starts = this.find(world.minX(), world.minZ(), world.minX() + size - 1, world.minZ() + size - 1);
      if (!starts.isEmpty()) {
         WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));

         for (int x = 0; x < size; x += 16) {
            for (int z = 0; z < size; z += 16) {
               ChunkPos chunk = new ChunkPos(world.minX() + x >> 4, world.minZ() + z >> 4);
               BoundingBox area = this.area(chunk);
               long seed = random.setDecorationSeed(this.origin.seed(), chunk.getMinBlockX(), chunk.getMinBlockZ());

               for (LandBuildings.Kind kind : this.kinds) {
                  boolean first = true;

                  for (StructureStart start : starts) {
                     if (start.getStructure() == kind.structure && isDry(kind.structure) && !this.failed.contains(start) && start.getBoundingBox().intersects(area)) {
                        if (first) {
                           random.setFeatureSeed(seed, kind.index, kind.structure.step().ordinal());
                           first = false;
                        }

                        try {
                           synchronized (start) {
                              start.placeInChunk(world, this.level.structureManager(), this.generator, random, area, chunk);
                           }
                        } catch (RuntimeException | LinkageError e) {
                           this.failed.add(start);
                           this.complain(String.valueOf(this.level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getKey(kind.structure)), e);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private record Kind(Structure structure, int index) {
   }

   private record Place(int spread, int chunkX, int chunkZ) {
   }

   private record Spread(StructureSet set, RandomSpreadStructurePlacement placement) {
   }
}
