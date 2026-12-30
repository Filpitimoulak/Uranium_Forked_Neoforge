package dev.uranium.generation.trees;

import com.google.common.collect.ImmutableList;
import dev.uranium.Uranium;
import it.unimi.dsi.fastutil.longs.LongAVLTreeSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ChunkTaskPriorityQueue;
import net.minecraft.server.level.LoadingChunkTracker;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkDependencies;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import org.jspecify.annotations.Nullable;

/**
 * generation.fixed_trees: chunks get their plants in a fixed order, so the same seed gives the same chunks, whichever way a player comes from. Each chunk of
 * a square of 2 x 2 has a turn, and waits for all neighbors with an earlier one. Around in a circle, because then nobody waits for a chunk that is more than
 * two away. Only in worlds that were made with it, they have a file that says so.
 */
public final class FixedTrees {
   public static final int TURNS = 4;
   /** How far the chunks can be that have to come first. */
   public static final int REACH = 2;
   /**
    * How many blocks around its chunk a plant belongs to the order. Two chunks with one between them have no order, but up to here they don't meet.
    * What reaches further waits in WaitingBlocks.
    */
   public static final int NEAR = 8;
   private static final String MARK = "uranium-fixed-trees.txt";
   private static final ChunkPyramid USUAL = ChunkPyramid.GENERATION_PYRAMID;
   private static volatile boolean active;
   /** Once for each time a world is opened. */
   private static final AtomicBoolean TOLD = new AtomicBoolean();

   private FixedTrees() {
   }

   /** Whether the world that runs now was made with fixed trees. */
   public static boolean isActive() {
      return active;
   }

   /** 0 comes first. The game works out negative places in the same way. */
   public static int turn(int chunkX, int chunkZ) {
      return (chunkX & 1) == 0 ? chunkZ & 1 : 3 - (chunkZ & 1);
   }

   /** Whether this place is too far from the chunk with this corner to have an order. */
   public static boolean isFar(int cornerX, int cornerZ, int x, int z) {
      return x < cornerX - NEAR || x >= cornerX + 16 + NEAR || z < cornerZ - NEAR || z >= cornerZ + 16 + NEAR;
   }

   /** Whether this place is 2 or more chunks away from the chunk with this corner. */
   public static boolean isBeyond(int cornerX, int cornerZ, int x, int z) {
      return x < cornerX - 16 || x >= cornerX + 32 || z < cornerZ - 16 || z >= cornerZ + 32;
   }

   /** Buildings of one kind that reach into the same chunk, by the chunk where each begins. Distant land takes them in the same order, see byStart. */
   public static LongSet inOrder(LongSet starts) {
      return new LongAVLTreeSet(starts);
   }

   /** The order of inOrder. */
   public static int byStart(ChunkPos a, ChunkPos b) {
      return Long.compare(a.pack(), b.pack());
   }

   /** They make new chunks with a queue of their own, which doesn't know the order and works on several chunks at once. */
   private static final List<String> OTHER_QUEUES = List.of("c2me", "moonrise");

   /** The mod beside which this part does nothing, whatever the player chose, or null. */
   public static @Nullable String besides(Predicate<String> isLoaded) {
      return OTHER_QUEUES.stream().filter(isLoaded).findFirst().orElse(null);
   }

   /** Before the first level of a world is there. */
   public static void open(Path world, boolean isNew) {
      open(world, isNew, FabricLoader.getInstance()::isModLoaded);
   }

   /**
    * The part is only on because somebody chose it, and a choice goes before what Modules says about other mods. So it is asked here once more: a world without the order
    * must not say that it has it. A mark that is there stays, and as long as the other mod is, the world goes on as if the part were off.
    */
   static void open(Path world, boolean isNew, Predicate<String> isLoaded) {
      String other = besides(isLoaded);
      if (other != null) {
         Uranium.LOGGER.warn("generation.fixed_trees does nothing beside {}, which makes new chunks in its own way", other);
         set(false);
         return;
      }

      Path mark = world.resolve(MARK);
      boolean isMarked = Files.exists(mark);
      if (!isMarked && isNew && !hasChunks(world)) {
         try {
            Files.createDirectories(world);
            Files.writeString(
               mark,
               "This world was made with Uranium's generation.fixed_trees. As long as this file is here and the part is on, new chunks get their trees in a fixed order.\n"
            );
            isMarked = true;
         } catch (IOException e) {
            Uranium.LOGGER.error("Could not mark the new world, so its trees don't get fixed places", e);
         }
      }

      Uranium.LOGGER
         .info(isMarked ? "New chunks of this world get their trees in a fixed order" : "generation.fixed_trees does nothing here, this world was made without it");
      set(isMarked);
   }

   /**
    * A half-made chunk that doesn't say it was made in order: the world was open without this part, or in another Uranium. Nobody can tell any more what it was before its
    * plants, so it is taken as it is. The order goes on with the chunks after it.
    */
   public static void foundForeign() {
      if (active && !TOLD.getAndSet(true)) {
         Uranium.LOGGER.info("Some half-made chunks of this world were made while generation.fixed_trees was off. Trees at their edge can stand elsewhere than distant land shows them");
      }
   }

   public static void close() {
      set(false);
   }

   private static boolean hasChunks(Path world) {
      try (Stream<Path> files = Files.exists(world) ? Files.find(world, 8, (file, any) -> file.toString().endsWith(".mca")) : Stream.empty()) {
         return files.findAny().isPresent();
      } catch (IOException | java.io.UncheckedIOException e) {
         return true;
      }
   }

   /** How far around a chunk the game looks for others is in fixed numbers. They have to be there before the first level is made. */
   private static void set(boolean on) {
      TOLD.set(false);
      ChunkPyramid pyramid = on ? wide() : USUAL;
      ChunkPyramid.GENERATION_PYRAMID = pyramid;
      ChunkLevel.FULL_CHUNK_STEP = pyramid.getStepTo(ChunkStatus.FULL);
      ChunkLevel.RADIUS_AROUND_FULL_CHUNK = ChunkLevel.FULL_CHUNK_STEP.accumulatedDependencies().getRadius();
      ChunkLevel.MAX_LEVEL = 33 + ChunkLevel.RADIUS_AROUND_FULL_CHUNK;
      LoadingChunkTracker.MAX_LEVEL = ChunkLevel.MAX_LEVEL + 1;
      ChunkTaskPriorityQueue.PRIORITY_LEVEL_COUNT = ChunkLevel.MAX_LEVEL + 2;
      active = on;
   }

   /** The usual steps, but from the plants on they reach further. What a step itself may look at stays as it is. */
   private static ChunkPyramid wide() {
      List<ChunkStep> steps = new ArrayList<>();

      for (ChunkStep step : USUAL.steps()) {
         ChunkDependencies all = step.accumulatedDependencies();
         if (!step.targetStatus().isBefore(ChunkStatus.FEATURES)) {
            // How far out plants are needed now. The step that makes them comes last in its own chunk.
            int planted = step.targetStatus() == ChunkStatus.FEATURES ? -1 : all.getRadiusOf(ChunkStatus.FEATURES);
            int reach = planted < 0 ? REACH + 1 : REACH;
            List<ChunkStatus> wide = new ArrayList<>();

            for (int distance = 0; distance < all.size() + REACH; distance++) {
               if (distance <= planted) {
                  wide.add(all.get(distance));
               } else {
                  wide.add(distance <= planted + reach ? ChunkStatus.FEATURES : all.get(distance - REACH));
               }
            }

            step = new ChunkStep(step.targetStatus(), step.directDependencies(), new ChunkDependencies(ImmutableList.copyOf(wide)), step.blockStateWriteRadius(), step.task());
         }

         steps.add(step);
      }

      return new ChunkPyramid(ImmutableList.copyOf(steps));
   }

   /**
    * Which chunks around one in the middle get plants, if those up to planted chunks away need theirs: also all that have to come before one of them.
    * Then, with a ring around it, the chunks that need ground. Both are squares with REACH + 1 more to each side, x first.
    */
   public static boolean[] planted(int chunkX, int chunkZ, int planted) {
      int around = planted + REACH + 1;
      int wide = 2 * around + 1;
      boolean[] needed = new boolean[wide * wide];

      for (int x = -planted; x <= planted; x++) {
         for (int z = -planted; z <= planted; z++) {
            needed[(x + around) * wide + z + around] = true;
         }
      }

      for (int turn = TURNS - 1; turn > 0; turn--) {
         for (int x = 1; x < wide - 1; x++) {
            for (int z = 1; z < wide - 1; z++) {
               if (needed[x * wide + z] && turn(chunkX + x - around, chunkZ + z - around) == turn) {
                  for (int i = 0; i < 9; i++) {
                     int nextX = x + i / 3 - 1;
                     int nextZ = z + i % 3 - 1;
                     needed[nextX * wide + nextZ] |= turn(chunkX + nextX - around, chunkZ + nextZ - around) < turn;
                  }
               }
            }
         }
      }

      return needed;
   }

   public static boolean[] withRing(boolean[] needed) {
      return grown(needed, (int)Math.round(Math.sqrt(needed.length)), 0, 1);
   }

   /** The same square with border more chunks to each side, and in it everything that is at most reach away. */
   private static boolean[] grown(boolean[] needed, int wide, int border, int reach) {
      int wider = wide + 2 * border;
      boolean[] all = new boolean[wider * wider];

      for (int i = 0; i < needed.length; i++) {
         if (needed[i]) {
            for (int x = Math.max(0, i / wide + border - reach); x <= Math.min(wider - 1, i / wide + border + reach); x++) {
               for (int z = Math.max(0, i % wide + border - reach); z <= Math.min(wider - 1, i % wide + border + reach); z++) {
                  all[x * wider + z] = true;
               }
            }
         }
      }

      return all;
   }

   /**
    * Which chunks around one have to go through which step before it can be finished. Not all of the square does, on the sides where nobody comes first it ends
    * earlier. x and z from the middle, z in the lower half.
    */
   public static final class Way {
      private static final Way[] WAYS = new Way[8];
      private final int[] starts;
      private final int[] biomes;
      private final int[] ground;
      private final int[][] turns = new int[TURNS][];

      static {
         for (int i = 0; i < WAYS.length; i++) {
            WAYS[i] = new Way(i >> 1 & 1, i & 1, i >> 2);
         }
      }

      private Way(int chunkX, int chunkZ, int planted) {
         boolean[] plants = planted(chunkX, chunkZ, planted);
         int wide = 2 * (planted + REACH + 1) + 1;
         boolean[] ring = withRing(plants);
         this.ground = places(ring, 0, 0, -1);
         // What the steps before the ground ask for: biomes of the chunks beside it, buildings and old chunks up to 8 further.
         this.biomes = places(grown(ring, wide, 1, 1), 0, 0, -1);
         this.starts = places(grown(ring, wide, 9, 9), 0, 0, -1);

         for (int turn = 0; turn < TURNS; turn++) {
            this.turns[turn] = places(plants, chunkX, chunkZ, turn);
         }
      }

      /** planted: up to where plants are needed, 0 or 1. */
      public static Way of(int chunkX, int chunkZ, int planted) {
         return WAYS[planted << 2 | (chunkX & 1) << 1 | chunkZ & 1];
      }

      private static int[] places(boolean[] needed, int chunkX, int chunkZ, int turn) {
         int wide = (int)Math.round(Math.sqrt(needed.length));
         return java.util.stream.IntStream.range(0, needed.length)
            .filter(i -> needed[i] && (turn < 0 || FixedTrees.turn(chunkX + i / wide - wide / 2, chunkZ + i % wide - wide / 2) == turn))
            .map(i -> i / wide - wide / 2 << 16 | i % wide - wide / 2 & 65535)
            .toArray();
      }

      /** For the steps up to the ground. */
      public int[] step(ChunkStatus status) {
         if (status.isBefore(ChunkStatus.STRUCTURE_REFERENCES)) {
            return this.starts;
         }

         return status.isBefore(ChunkStatus.BIOMES) ? this.biomes : this.ground;
      }

      public int[] turn(int turn) {
         return this.turns[turn];
      }
   }
}
