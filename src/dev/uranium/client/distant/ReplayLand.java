package dev.uranium.client.distant;

import dev.uranium.Uranium;
import dev.uranium.distant.KnownLand;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

/**
 * Keeps distant land of a replay as it is at this moment of the replay. Explorer only reads chunks around the camera, but what was built happened around the player who recorded, and the camera may be far
 * away from there. The server of the replay has those chunks, and it runs inside this game. All reading is done on its thread, which changes them.
 */
public final class ReplayLand {
   private static final long MILLIS_BETWEEN_STEPS = 50L;
   private static final long MILLIS_BETWEEN_LOOKS = 1000L;
   /** So often a chunk in which somebody builds is read again. */
   private static final long MILLIS_BETWEEN_READS = 500L;
   /** Of the 50 ms of each tick. In a test without the game, reading one chunk took 0.03 to 0.15 ms. */
   private static final long NANOS_PER_STEP = 2_000_000L;
   /** While there are chunks that were never read, as after the start and after a jump. */
   private static final long NANOS_FOR_FRESH = 8_000_000L;
   private static final int LOOKS_BEFORE_REPORT = 10;
   private static volatile @Nullable ReplayLand current;
   private final ServerLevel level;
   private final KnownLand known;
   /** Chunks in which a block changed since they were read, and when that began. Any thread of the server may add one. */
   private final Map<Long, Long> changed = new ConcurrentHashMap<>();
   private final AtomicBoolean waiting = new AtomicBoolean();
   private volatile boolean closed;
   private long lastStep;
   // From here on only for the server's thread.
   private final LongOpenHashSet read = new LongOpenHashSet();
   private final LongArrayList all = new LongArrayList();
   private final LongArrayList fresh = new LongArrayList();
   private long lastLook;
   private int next;
   private int looks;
   private int changes;

   ReplayLand(ServerLevel level, KnownLand known) {
      this.level = level;
      this.known = known;
      current = this;
   }

   /** From every chunk of a server, so it has to be quick while no replay is shown. */
   public static void change(LevelChunk chunk) {
      ReplayLand land = current;
      if (land != null && chunk.getLevel() == land.level) {
         land.changed.putIfAbsent(chunk.getPos().pack(), Util.getMillis());
      }
   }

   /** Once in each frame. */
   void update() {
      long now = Util.getMillis();
      if (now - this.lastStep >= MILLIS_BETWEEN_STEPS && this.waiting.compareAndSet(false, true)) {
         this.lastStep = now;
         this.level.getServer().execute(this::step);
      }
   }

   private void step() {
      try {
         if (!this.closed) {
            this.work();
         }
      } catch (RuntimeException e) {
         Uranium.LOGGER.warn("Distant land no longer follows this replay", e);
         this.close();
      } finally {
         this.waiting.set(false);
      }
   }

   private void work() {
      long start = System.nanoTime();
      long now = Util.getMillis();
      if (now - this.lastLook >= MILLIS_BETWEEN_LOOKS) {
         this.lastLook = now;
         this.look();
      }

      long end = start + (this.fresh.isEmpty() ? NANOS_PER_STEP : NANOS_FOR_FRESH);

      for (Map.Entry<Long, Long> entry : this.changed.entrySet()) {
         if (System.nanoTime() >= end) {
            return;
         }

         // Taken away first: what changes while it is read counts as a new change.
         if (now - entry.getValue() >= MILLIS_BETWEEN_READS && this.changed.remove(entry.getKey(), entry.getValue())) {
            this.read(entry.getKey());
            this.changes++;
         }
      }

      while (!this.fresh.isEmpty() && System.nanoTime() < end) {
         this.read(this.fresh.removeLong(this.fresh.size() - 1));
      }

      // A jump in time may put other blocks into a chunk without a word, so all of them are looked through again and again.
      for (int i = 0; i < this.all.size() && System.nanoTime() < end; i++) {
         this.next = (this.next + 1) % this.all.size();
         this.read(this.all.getLong(this.next));
      }
   }

   private void look() {
      this.all.clear();
      this.fresh.clear();
      this.level.getChunkSource().chunkMap.forEachReadyToSendChunk(chunk -> this.all.add(chunk.getPos().pack()));
      this.read.retainAll(new LongOpenHashSet(this.all));

      for (int i = 0; i < this.all.size(); i++) {
         if (!this.read.contains(this.all.getLong(i))) {
            this.fresh.add(this.all.getLong(i));
         }
      }

      if (++this.looks == LOOKS_BEFORE_REPORT) {
         Uranium.LOGGER.info("Distant land follows this replay: its server has {} chunks, {} of them were read, {} times one that had changed", this.all.size(), this.read.size(), this.changes);
      }
   }

   private void read(long pos) {
      ServerChunkCache chunks = this.level.getChunkSource();
      LevelChunk chunk = chunks.getChunkNow(ChunkPos.getX(pos), ChunkPos.getZ(pos));
      if (chunk != null) {
         this.read.add(pos);
         this.known.remember(chunk, this.level.getSeaLevel());
      }
   }

   void close() {
      this.closed = true;
      if (current == this) {
         current = null;
      }
   }
}
