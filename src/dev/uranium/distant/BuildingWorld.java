package dev.uranium.distant;

import dev.uranium.generation.trees.FixedTrees;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Block.UpdateFlags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import org.jspecify.annotations.Nullable;

/** The exact ground around one building, without anything that grows, and what the game builds on it. Pieces of the ground are only worked out where a building asks for them. */
final class BuildingWorld extends MadeWorld {
   private static final int SIDE = 32;
   private final LandSource source;
   private final Map<ChunkPos, BuildingWorld.Ground> grounds = new HashMap<>();
   private final Long2ObjectOpenHashMap<BlockState> built = new Long2ObjectOpenHashMap<>();
   private final Map<BlockPos, BlockEntity> entities = new HashMap<>();
   /** Fences, torches and the like, which the game fits to their neighbors when it is done with a chunk. */
   private final LongOpenHashSet unfinished = new LongOpenHashSet();
   /** The highest block that anything was set to. */
   private int highest = Integer.MIN_VALUE;
   private final BiomeManager zoom;
   private final ChunkAccess chunk;
   /** The chunk whose part of the building is made, or null. */
   private @Nullable ChunkPos turn;
   private BuildingWorld.@Nullable Ground last;

   BuildingWorld(LandOrigin origin, LandSource source) {
      super(origin);
      this.source = source;
      this.zoom = new BiomeManager((x, y, z) -> this.ground(x << 2, z << 2).biome(x << 2, z << 2), BiomeManager.obfuscateSeed(origin.seed()));
      this.chunk = new BuildingWorld.UnfinishedChunk(origin.level(), this.unfinished);
   }

   int grounds() {
      return this.grounds.size();
   }

   /** What comes now is the part of this chunk, or no chunk's. */
   void startChunk(@Nullable ChunkPos chunk) {
      this.turn = FixedTrees.isActive() ? chunk : null;
   }

   /** In a world with fixed trees nobody looks 2 chunks away, see FarPlants. The limit on how many blocks of a piece may change has to come out as it does there. */
   private boolean isBeyond(int x, int z) {
      return this.turn != null && FixedTrees.isBeyond(this.turn.getMinBlockX(), this.turn.getMinBlockZ(), x, z);
   }

   private BuildingWorld.Ground ground(int x, int z) {
      BuildingWorld.Ground last = this.last;
      if (last == null || last.x != x >> 5 || last.z != z >> 5) {
         last = this.last = this.grounds.computeIfAbsent(new ChunkPos(x >> 5, z >> 5), place -> {
            LandTile tile = new LandTile(0, place.x(), place.z());
            tile.isForBuilding = true;
            this.source.fill(tile);
            return new BuildingWorld.Ground(tile);
         });
      }

      return last;
   }

   @Override
   public BlockState getBlockState(BlockPos pos) {
      if (this.isBeyond(pos.getX(), pos.getZ())) {
         return AIR;
      }

      BlockState built = this.built.get(pos.asLong());
      return built == null ? this.ground(pos.getX(), pos.getZ()).block(pos.getX(), pos.getY(), pos.getZ()) : built;
   }

   @Override
   public boolean setBlock(BlockPos pos, BlockState state, @UpdateFlags int flags, int limit) {
      if (!this.isOutsideBuildHeight(pos)) {
         this.built.put(pos.asLong(), state);
         this.highest = Math.max(this.highest, pos.getY());
         if (!this.entities.isEmpty()) {
            this.entities.remove(pos);
         }
      }

      return true;
   }

   /** Chests draw a number for what lies in them, and what comes after them in the same chunk gets other numbers if they don't. */
   @Override
   public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
      if (this.isBeyond(pos.getX(), pos.getZ())) {
         return null;
      }

      BlockState state = this.built.get(pos.asLong());
      if (state == null || !(state.getBlock() instanceof EntityBlock block)) {
         return null;
      }

      return this.entities.computeIfAbsent(pos.immutable(), place -> block.newBlockEntity(place, state));
   }

   @Override
   public int getHeight(Types type, int x, int z) {
      if (this.isBeyond(x, z)) {
         return this.getMinY();
      }

      BuildingWorld.Ground ground = this.ground(x, z);
      int bare = type == Types.OCEAN_FLOOR_WG || type == Types.OCEAN_FLOOR ? ground.bed(x, z) : ground.surface(x, z);
      if (type == Types.WORLD_SURFACE_WG || type == Types.OCEAN_FLOOR_WG || this.built.isEmpty()) {
         return Math.max(this.getMinY(), bare + 1);
      }

      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

      for (int y = Math.min(this.getMaxY(), Math.max(bare + LandBlocks.UP, this.highest)); y > this.getMinY(); y--) {
         BlockState state = this.getBlockState(pos.set(x, y, z));
         if (type.isOpaque().test(state)) {
            return y + 1;
         }
      }

      return this.getMinY();
   }

   @Override
   public Holder<Biome> getBiome(int x, int y, int z) {
      return this.zoom.getBiome(x, y, z);
   }

   @Override
   public ChunkAccess getChunk(int chunkX, int chunkZ, ChunkStatus status, boolean loadOrGenerate) {
      return this.chunk;
   }

   /** As the game does when a chunk is ready. Then only what differs from the ground is kept. */
   Blueprint finish(long start) {
      for (long place : new LongArrayList(this.unfinished)) {
         BlockPos pos = BlockPos.of(place);
         BlockState state = this.getBlockState(pos);
         if (!(state.getBlock() instanceof LiquidBlock)) {
            this.built.put(place, Block.updateFromNeighbourShapes(state, this, pos));
         }
      }

      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      this.built.long2ObjectEntrySet().removeIf(entry -> {
         pos.set(entry.getLongKey());
         BlockState bare = this.ground(pos.getX(), pos.getZ()).block(pos.getX(), pos.getY(), pos.getZ());
         return bare == entry.getValue() || bare.isAir() && entry.getValue().isAir();
      });
      return Blueprint.of(this.built, start);
   }

   private static final class Ground {
      private final int x;
      private final int z;
      private final LandTile tile;
      private final int words;
      private final int minY;
      private final long[] solid;
      private final long[] water;

      Ground(LandTile tile) {
         LandBlocks blocks = tile.blocks;
         this.x = tile.x >> 5;
         this.z = tile.z >> 5;
         this.tile = tile;
         this.words = blocks.words();
         this.minY = blocks.minY;
         this.solid = new long[SIDE * SIDE * this.words];
         this.water = new long[SIDE * SIDE * this.words];

         for (int x = 0; x < SIDE; x++) {
            int from = blocks.index(x, 0) * this.words;
            System.arraycopy(blocks.solid, from, this.solid, x * SIDE * this.words, SIDE * this.words);
            System.arraycopy(blocks.water, from, this.water, x * SIDE * this.words, SIDE * this.words);
         }

         // Every thread has only one of them. The next piece of ground will be in there.
         tile.blocks = null;
      }

      private boolean has(long[] bits, int x, int y, int z) {
         int bit = ((x & 31) * SIDE + (z & 31)) * this.words * 64 + y - this.minY;
         return (bits[bit >> 6] >>> bit & 1L) != 0L;
      }

      BlockState block(int x, int y, int z) {
         if (y < this.minY || y >= this.minY + this.words * 64) {
            return y < this.minY ? Blocks.STONE.defaultBlockState() : AIR;
         }

         if (!this.has(this.solid, x, y, z)) {
            return this.has(this.water, x, y, z) ? WATER : AIR;
         }

         int i = LandTile.index(x & 31, z & 31);
         int deep = this.tile.ground[i] - y;
         BlockState block = deep == 0 ? this.top(i) : deep > 0 && deep < LandTile.DEEP ? this.tile.deep[i] : null;
         return block == null ? Blocks.STONE.defaultBlockState() : block;
      }

      /** Snow falls after everything is built. */
      private @Nullable BlockState top(int i) {
         BlockState top = this.tile.top[i];
         return top != null && this.tile.snow[i] && top.getBlock() instanceof SnowyBlock ? top.setValue(SnowyBlock.SNOWY, false) : top;
      }

      int bed(int x, int z) {
         return this.tile.ground[LandTile.index(x & 31, z & 31)];
      }

      int surface(int x, int z) {
         int i = LandTile.index(x & 31, z & 31);
         return Math.max(this.tile.ground[i], this.tile.water[i]);
      }

      Holder<Biome> biome(int x, int z) {
         return this.tile.biome[LandTile.index(x & 31, z & 31)];
      }
   }

   private static final class UnfinishedChunk extends MadeWorld.NoChunk {
      private final LongOpenHashSet unfinished;

      UnfinishedChunk(ServerLevel level, LongOpenHashSet unfinished) {
         super(level);
         this.unfinished = unfinished;
      }

      @Override
      public void markPosForPostProcessing(BlockPos pos) {
         this.unfinished.add(pos.asLong());
      }
   }
}
