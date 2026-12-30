package dev.uranium.generation.trees;

import com.mojang.serialization.Codec;
import dev.uranium.Uranium;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * What a chunk keeps until all chunks around it have their plants: its ground as it was before the first plant, which is all that chunks further away may see
 * of it, and the blocks that they want to put there. Those come last, always in the same order, and only where nothing else has changed.
 */
public final class WaitingBlocks {
   private static final String TAG = "uranium:waiting_blocks";
   /** Instead of a height: a file from before that was in it. */
   private static final int UNKNOWN = Integer.MIN_VALUE;
   /** The tallest world has 254. */
   private static final int MOST_SECTIONS = 256;
   /** The height of the lowest of these sections, in sections. Another data pack can make the world begin or end elsewhere before this chunk goes on. */
   private int lowest;
   private @Nullable PalettedContainer<BlockState>[] bare;
   private final Map<Heightmap.Types, long[]> heights = new EnumMap<>(Heightmap.Types.class);
   private final List<WaitingBlocks.Waiting> waiting = new ArrayList<>();

   /** All chunks that aren't finished have a place for these. */
   public interface Holder {
      @Nullable WaitingBlocks uranium$waiting();

      void uranium$setWaiting(@Nullable WaitingBlocks waiting);
   }

   /** A block that waits. */
   public static final class Waiting {
      private final long pos;
      /** Which of the chunks around wants it. */
      private final int from;
      /** What is there without any plants. */
      private final BlockState seen;
      private final BlockState state;
      /** What a chest or a beehive holds, as in a file. */
      private @Nullable CompoundTag inside;
      /** The same as long as its chunk gets its plants, for the plant that wants to put something in. */
      private @Nullable BlockEntity entity;
      private HolderGetter.@Nullable Provider registries;

      private Waiting(long pos, int from, BlockState seen, BlockState state) {
         this.pos = pos;
         this.from = from;
         this.seen = seen;
         this.state = state;
      }

      public BlockState state() {
         return this.state;
      }

      /** As WorldGenRegion.getBlockEntity: made when somebody asks for the first time, and never missing where the block should have one. */
      public @Nullable BlockEntity entity(HolderGetter.Provider registries) {
         if (this.entity == null && this.state.getBlock() instanceof EntityBlock block) {
            this.entity = block.newBlockEntity(BlockPos.of(this.pos), this.state);
            this.registries = registries;
         }

         return this.entity;
      }

      /** The same chunk set a chest here before and now only turns it: what is in it stays, as in the game. */
      public void takeOver(WaitingBlocks.Waiting earlier) {
         if (earlier.entity != null && earlier.entity.isValidBlockState(this.state)) {
            this.entity = earlier.entity;
            this.entity.setBlockState(this.state);
            this.registries = earlier.registries;
            earlier.entity = null;
         }
      }

      /** For a file: whatever a plant still does to the block doesn't change it. */
      private WaitingBlocks.Waiting still() {
         if (this.entity == null) {
            return this;
         }

         WaitingBlocks.Waiting still = new WaitingBlocks.Waiting(this.pos, this.from, this.seen, this.state);
         try {
            still.inside = this.entity.saveWithFullMetadata(this.registries);
         } catch (RuntimeException | LinkageError e) {
            // Of a mod. Without this the whole chunk wouldn't be saved.
            Uranium.LOGGER.warn("What is in {} at {} can't be saved, only the block is", this.state, BlockPos.of(this.pos), e);
         }

         return still;
      }
   }

   @SuppressWarnings("unchecked")
   private WaitingBlocks(int lowest, int sections) {
      this.lowest = lowest;
      this.bare = new PalettedContainer[sections];
   }

   /** Null for chunks that are finished or have no ground yet. */
   private static @Nullable WaitingBlocks of(ChunkAccess chunk, boolean make) {
      if (!isOpen(chunk)) {
         return null;
      }

      WaitingBlocks.Holder holder = (WaitingBlocks.Holder)chunk;
      WaitingBlocks blocks = holder.uranium$waiting();
      if (blocks == null && make) {
         blocks = new WaitingBlocks(chunk.getMinSectionY(), chunk.getSectionsCount());

         for (Entry<Heightmap.Types, Heightmap> height : chunk.getHeightmaps()) {
            blocks.heights.put(height.getKey(), height.getValue().getRawData().clone());
         }

         holder.uranium$setWaiting(blocks);
      }

      return blocks;
   }

   /** Whether plants from the chunks around can still come. */
   public static boolean isOpen(ChunkAccess chunk) {
      ChunkStatus status = chunk.getPersistedStatus();
      return chunk instanceof ProtoChunk && !(chunk instanceof ImposterProtoChunk) && !status.isBefore(ChunkStatus.TERRAIN) && status.isBefore(ChunkStatus.LIGHT);
   }

   /** Before a block of this section changes. */
   public static void keep(ChunkAccess chunk, int section) {
      WaitingBlocks blocks = of(chunk, true);
      if (blocks != null && section >= 0 && section < blocks.bare.length && blocks.bare[section] == null) {
         blocks.bare[section] = chunk.getSection(section).getStates().copy();
      }
   }

   /** The block that was here before all plants. */
   public static BlockState bare(ChunkAccess chunk, BlockPos pos) {
      WaitingBlocks blocks = of(chunk, false);
      if (blocks != null && !chunk.isOutsideBuildHeight(pos.getY())) {
         int i = chunk.getSectionIndex(pos.getY());
         PalettedContainer<BlockState> section = i < blocks.bare.length ? blocks.bare[i] : null;
         if (section != null) {
            return section.get(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
         }
      }

      return chunk.getBlockState(pos);
   }

   /** As ChunkAccess.getHeight, before all plants. */
   public static int bareHeight(ChunkAccess chunk, Heightmap.Types type, int x, int z) {
      WaitingBlocks blocks = of(chunk, false);
      long[] heights = blocks == null ? null : blocks.heights.get(type);
      if (heights == null) {
         return chunk.getHeight(type, x & 15, z & 15);
      }

      Heightmap height = new Heightmap(chunk, type);
      height.setRawData(chunk, type, heights);
      return height.getHighestTaken(x & 15, z & 15);
   }

   /** fromX, fromZ: the chunk that wants it, seen from this one. */
   public static WaitingBlocks.Waiting add(ChunkAccess chunk, int fromX, int fromZ, BlockPos pos, BlockState state) {
      WaitingBlocks.Waiting block = new WaitingBlocks.Waiting(pos.asLong(), (fromX + 1) * 3 + fromZ + 1, bare(chunk, pos), state);
      of(chunk, true).waiting.add(block);
      return block;
   }

   public interface Place {
      /** entity: what a plant has asked for since the chunk was loaded. inside: the same from a file. Both null if nobody has put anything in. */
      void put(BlockPos pos, BlockState state, @Nullable BlockEntity entity, @Nullable CompoundTag inside);
   }

   /** All chunks around have their plants now. */
   public static void finish(ChunkAccess chunk, WaitingBlocks.Place place) {
      WaitingBlocks blocks = of(chunk, false);
      if (blocks != null) {
         // Those of one chunk stay in their order. A later block of the same chunk replaces an earlier one.
         blocks.waiting.sort(Comparator.comparingInt(block -> block.from));
         Map<Long, WaitingBlocks.Waiting> last = new java.util.LinkedHashMap<>();

         for (WaitingBlocks.Waiting block : blocks.waiting) {
            last.merge(block.pos, block, (one, other) -> one.from == other.from ? other : one);
         }

         for (WaitingBlocks.Waiting block : last.values()) {
            BlockPos pos = BlockPos.of(block.pos);
            if (chunk.getBlockState(pos) == block.seen) {
               place.put(pos, block.state, block.entity, block.inside);
            }
         }

         ((WaitingBlocks.Holder)chunk).uranium$setWaiting(null);
      }
   }

   /** For a file that is written later, while this chunk may go on. The sections in here never change. */
   public static @Nullable WaitingBlocks copyOf(ChunkAccess chunk) {
      WaitingBlocks blocks = of(chunk, false);
      if (blocks == null) {
         // Also a chunk that keeps nothing says that it was made in order, see isMissing.
         return FixedTrees.isActive() && isOpen(chunk) ? new WaitingBlocks(chunk.getMinSectionY(), chunk.getSectionsCount()) : null;
      }

      WaitingBlocks copy = new WaitingBlocks(blocks.lowest, blocks.bare.length);
      System.arraycopy(blocks.bare, 0, copy.bare, 0, copy.bare.length);
      copy.heights.putAll(blocks.heights);

      for (WaitingBlocks.Waiting block : blocks.waiting) {
         copy.waiting.add(block.still());
      }

      return copy;
   }

   public void write(CompoundTag chunk, PalettedContainerFactory containers) {
      CompoundTag tag = new CompoundTag();
      CompoundTag sections = new CompoundTag();

      for (int i = 0; i < this.bare.length; i++) {
         if (this.bare[i] != null) {
            sections.store(Integer.toString(i), containers.blockStatesContainerCodec(), this.bare[i]);
         }
      }

      CompoundTag heights = new CompoundTag();
      this.heights.forEach((type, data) -> heights.putLongArray(type.getSerializationKey(), data));
      List<BlockState> kinds = new ArrayList<>();
      LongArrayList places = new LongArrayList();
      int[] what = new int[3 * this.waiting.size()];
      ListTag insides = new ListTag();

      for (int i = 0; i < this.waiting.size(); i++) {
         WaitingBlocks.Waiting block = this.waiting.get(i);
         places.add(block.pos);
         what[3 * i] = block.from;
         what[3 * i + 1] = kind(kinds, block.seen);
         what[3 * i + 2] = kind(kinds, block.state);
         if (block.inside != null) {
            CompoundTag inside = new CompoundTag();
            inside.putInt("block", i);
            inside.put("inside", block.inside);
            insides.add(inside);
         }
      }

      tag.putInt("sections_count", this.bare.length);
      tag.putInt("lowest_section", this.lowest);
      tag.put("ground", sections);
      tag.put("heights", heights);
      tag.store("kinds", KINDS, kinds);
      tag.putLongArray("places", places.toLongArray());
      tag.putIntArray("blocks", what);
      if (!insides.isEmpty()) {
         tag.put("insides", insides);
      }

      chunk.put(TAG, tag);
   }

   /**
    * Puts what was kept where it belongs in this chunk, if the world is taller, lower or deeper now. The game does the same with its sections. What lies outside is
    * gone, and new sections have nothing kept. Without knowing where the sections were, only the blocks that wait stay: each of them is only put where the block that
    * it was meant for still is.
    */
   @SuppressWarnings("unchecked")
   public void fit(ChunkAccess chunk) {
      int lowest = chunk.getMinSectionY();
      int count = chunk.getSectionsCount();
      int before = this.lowest == UNKNOWN && this.bare.length == count ? lowest : this.lowest;
      if (before != lowest || this.bare.length != count) {
         PalettedContainer<BlockState>[] kept = this.bare;
         this.bare = new PalettedContainer[count];

         for (int i = 0; before != UNKNOWN && i < count; i++) {
            int from = lowest + i - before;
            this.bare[i] = from >= 0 && from < kept.length ? kept[from] : null;
         }

         if (before == UNKNOWN) {
            this.heights.clear();
         } else {
            this.heights.replaceAll((type, data) -> moved(data, 16 * before, 16 * kept.length, 16 * lowest, 16 * count));
            this.heights.values().removeIf(data -> data.length == 0);
         }
      }

      this.lowest = lowest;
   }

   /** Heights are saved as numbers above the lowest block, with as many bits as the tallest one needs. Empty if they don't fit to what the file says. */
   private static long[] moved(long[] data, int fromY, int fromHeight, int toY, int toHeight) {
      int bits = Mth.ceillog2(fromHeight + 1);
      if (fromHeight == 0 || data.length != Mth.positiveCeilDiv(256, 64 / bits)) {
         return new long[0];
      }

      SimpleBitStorage before = new SimpleBitStorage(bits, 256, data);
      SimpleBitStorage now = new SimpleBitStorage(Mth.ceillog2(toHeight + 1), 256);

      for (int i = 0; i < 256; i++) {
         now.set(i, Math.clamp(before.get(i) + fromY - toY, 0, toHeight));
      }

      return now.getRaw();
   }

   /** Then nothing is known about the chunk but that it was made in order. What it is before its first plant is still to be kept. */
   public boolean isEmpty() {
      return this.waiting.isEmpty() && this.heights.isEmpty() && Arrays.stream(this.bare).allMatch(section -> section == null);
   }

   private static final Codec<List<BlockState>> KINDS = BlockState.CODEC.listOf();

   private static int kind(List<BlockState> kinds, BlockState state) {
      int kind = kinds.indexOf(state);
      if (kind < 0) {
         kind = kinds.size();
         kinds.add(state);
      }

      return kind;
   }

   public static @Nullable WaitingBlocks read(CompoundTag chunk, PalettedContainerFactory containers) {
      CompoundTag tag = chunk.getCompound(TAG).orElse(null);
      if (tag == null) {
         return null;
      }

      WaitingBlocks blocks = new WaitingBlocks(tag.getIntOr("lowest_section", UNKNOWN), Math.clamp(tag.getIntOr("sections_count", 0), 0, MOST_SECTIONS));
      CompoundTag sections = tag.getCompoundOrEmpty("ground");

      for (int i = 0; i < blocks.bare.length; i++) {
         blocks.bare[i] = sections.read(Integer.toString(i), containers.blockStatesContainerCodec()).orElse(null);
      }

      CompoundTag heights = tag.getCompoundOrEmpty("heights");

      for (Heightmap.Types type : Heightmap.Types.values()) {
         heights.getLongArray(type.getSerializationKey()).ifPresent(data -> blocks.heights.put(type, data));
      }

      // Each by itself: as a list, the block of a mod that is gone would drop out, and all numbers behind it would stand for another block.
      List<@Nullable BlockState> kinds = new ArrayList<>();

      for (Tag kind : tag.getListOrEmpty("kinds")) {
         kinds.add(BlockState.CODEC.parse(NbtOps.INSTANCE, kind).result().orElse(null));
      }

      long[] places = tag.getLongArray("places").orElse(new long[0]);
      int[] what = tag.getIntArray("blocks").orElse(new int[0]);
      Map<Integer, CompoundTag> insides = new HashMap<>();

      for (Tag inside : tag.getListOrEmpty("insides")) {
         if (inside instanceof CompoundTag one) {
            one.getCompound("inside").ifPresent(data -> insides.put(one.getIntOr("block", -1), data));
         }
      }

      boolean isWhole = what.length == 3 * places.length && Arrays.stream(what).allMatch(n -> n >= 0);

      for (int i = 0; isWhole && i < places.length; i++) {
         BlockState seen = what[3 * i + 1] < kinds.size() ? kinds.get(what[3 * i + 1]) : null;
         BlockState state = what[3 * i + 2] < kinds.size() ? kinds.get(what[3 * i + 2]) : null;
         if (seen != null && state != null) {
            WaitingBlocks.Waiting block = new WaitingBlocks.Waiting(places[i], what[3 * i], seen, state);
            block.inside = insides.get(i);
            blocks.waiting.add(block);
         }
      }

      return blocks;
   }
}
