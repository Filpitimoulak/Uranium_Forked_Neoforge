package dev.uranium.client.distant;

import dev.uranium.Uranium;
import dev.uranium.distant.KnownLand;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * Keeps distant land of a replay as it is at this moment of the replay. Explorer only reads chunks around the camera, but what was built happened around the player who recorded, and the camera may be far
 * away from there. The server of the replay has those chunks, and it runs inside this game. All reading is done on its thread, which changes them.
 */
public final class ReplayLand {
   private static final long MILLIS_BETWEEN_STEPS = 50L;
   private static final long MILLIS_BETWEEN_LOOKS = 1000L;
   /** So often a chunk in which somebody builds is read again. Longer than a soft change, or the next one would cut it short. */
   private static final long MILLIS_BETWEEN_READS = 1000L;
   /** What changes together is read together. */
   private static final long MILLIS_TO_SETTLE = 100L;
   /** Of the 50 ms of each tick. In a test without the game, reading one chunk took 0.03 to 0.15 ms. */
   private static final long NANOS_PER_STEP = 2_000_000L;
   /** While there are chunks that were never read, as after the start and after a jump. */
   private static final long NANOS_FOR_FRESH = 8_000_000L;
   private static final int LOOKS_BETWEEN_REPORTS = 10;
   /** After a jump in time every chunk may have changed at once. */
   private static final int MANY = 32;
   private static volatile @Nullable ReplayLand current;
   private final ServerLevel level;
   private final KnownLand known;
   /** Chunks in which a block changed since they were read, and when that began. Any thread of the server may add one. */
   private final Map<Long, Long> changed = new ConcurrentHashMap<>();
   private final AtomicBoolean waiting = new AtomicBoolean();
   private volatile boolean closed;
   /** Where all levels of the land are kept ready, in chunks. */
   record Around(int x, int z, int radius) {
   }

   private volatile @Nullable Around around;
   /** For the report: how many pieces belong there, and how many of them are missing or outdated. */
   private volatile int ready, unready;
   /** When a chunk that changed was read last. */
   private final Map<Long, Long> readAt = new HashMap<>();
   /** The entity whose eyes this game looks through, and where the camera is. */
   private volatile int viewer;
   private volatile long camera;
   private volatile int seen;
   private long lastStep;
   // From here on only for the server's thread.
   private final LongOpenHashSet read = new LongOpenHashSet();
   private final LongArrayList all = new LongArrayList();
   private final LongArrayList fresh = new LongArrayList();
   private long lastLook;
   private int next;
   private int looks;
   private int changes;
   private @Nullable UUID recorder;
   /** Where the chunks around the player who recorded are kept loaded. */
   private @Nullable ChunkPos kept;
   private int keptRadius;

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
   @Nullable Around around() {
      return this.around;
   }

   void tell(int ready, int unready) {
      this.ready = ready;
      this.unready = unready;
   }

   void update(int viewer, int chunkX, int chunkZ, int viewDistance) {
      this.seen = viewDistance;
      this.viewer = viewer;
      this.camera = ChunkPos.pack(chunkX, chunkZ);
      long now = Util.getMillis();
      if (now - this.lastStep >= MILLIS_BETWEEN_STEPS && this.waiting.compareAndSet(false, true)) {
         this.lastStep = now;
         this.level.getServer().execute(this::step);
      }
   }

   private void step() {
      try {
         if (this.closed) {
            this.letGo();
         } else {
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

      long end = start + (this.fresh.isEmpty() && this.changed.size() < MANY ? NANOS_PER_STEP : NANOS_FOR_FRESH);

      for (Map.Entry<Long, Long> entry : this.changed.entrySet()) {
         if (System.nanoTime() >= end) {
            return;
         }

         // Taken away first: what changes while it is read counts as a new change.
         if (now - entry.getValue() >= MILLIS_TO_SETTLE && now - this.readAt.getOrDefault(entry.getKey(), 0L) >= MILLIS_BETWEEN_READS && this.changed.remove(entry.getKey(), entry.getValue())) {
            this.readAt.put(entry.getKey(), now);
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

   /**
    * The server of a replay only needs chunks where somebody looks. Blocks that change in a chunk that isn't loaded would never be seen here, so those around the player who recorded stay loaded, wherever the
    * camera is.
    */
   private void keepLoaded() {
      Player player = null;

      for (Entity entity : this.level.getAllEntities()) {
         if (entity instanceof Player other && other.getId() != this.viewer) {
            if (other.getUUID().equals(this.recorder)) {
               player = other;
               break;
            }

            // A replay begins where its recorder stands. Others who were recorded may be anywhere around.
            if (player == null || distance(other.chunkPosition(), this.camera) < distance(player.chunkPosition(), this.camera)) {
               player = other;
            }
         }
      }

      if (player != null) {
         this.recorder = player.getUUID();
         ChunkPos at = player.chunkPosition();
         int radius = Math.min(33, this.level.getServer().getPlayerList().getViewDistance() + 1);
         if (!at.equals(this.kept) || radius != this.keptRadius) {
            this.level.getChunkSource().addTicketWithRadius(TicketType.PLAYER_LOADING, at, radius);
            this.letGo();
            this.kept = at;
            this.keptRadius = radius;
            this.around = new Around(at.x(), at.z(), radius);
         }
      }
   }

   private void letGo() {
      if (this.kept != null) {
         ChunkPos at = this.kept;
         this.kept = null;
         this.level.getChunkSource().removeTicketWithRadius(TicketType.PLAYER_LOADING, at, this.keptRadius);
      }
   }

   private static int distance(ChunkPos one, long other) {
      return Math.max(Math.abs(one.x() - ChunkPos.getX(other)), Math.abs(one.z() - ChunkPos.getZ(other)));
   }

   private void look() {
      this.keepLoaded();
      this.all.clear();
      this.fresh.clear();
      this.level.getChunkSource().chunkMap.forEachReadyToSendChunk(chunk -> this.all.add(chunk.getPos().pack()));
      this.read.retainAll(new LongOpenHashSet(this.all));

      for (int i = 0; i < this.all.size(); i++) {
         if (!this.read.contains(this.all.getLong(i)) && !this.isSeen(this.all.getLong(i))) {
            this.fresh.add(this.all.getLong(i));
         }
      }

      if (++this.looks % LOOKS_BETWEEN_REPORTS == 0) {
         int close = 0;

         for (int i = 0; this.kept != null && i < this.all.size(); i++) {
            close += distance(this.kept, this.all.getLong(i)) <= 8 ? 1 : 0;
         }

         Uranium.LOGGER.info("Distant land follows this replay: {} chunks loaded, {} not read yet, {} times one that had changed, {} waiting; the recorder is {}, {} of the 289 closest to it are loaded; light above the ground there is {} of 15; of {} pieces around it at all levels, {} aren't ready", this.all.size(),
            this.fresh.size(), this.changes, this.changed.size(), this.kept == null ? "not found" : distance(this.kept, this.camera) + " chunks away from the camera", close, this.light(), this.ready, this.unready);
      }
   }

   /** Around the camera Explorer reads what is in the picture. Only one of the two reads a chunk: if they didn't agree on it, land would change to and fro. */
   private boolean isSeen(long pos) {
      long camera = this.camera;
      return Math.max(Math.abs(ChunkPos.getX(pos) - ChunkPos.getX(camera)), Math.abs(ChunkPos.getZ(pos) - ChunkPos.getZ(camera))) <= this.seen;
   }

   /** Overhangs are only found with light, see SurfaceReader. */
   private int light() {
      return this.kept == null ? -1 : this.level.getBrightness(LightLayer.SKY, this.level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, this.kept.getWorldPosition()).above());
   }

   private void read(long pos) {
      if (this.isSeen(pos)) {
         this.read.remove(pos);
         return;
      }

      ServerChunkCache chunks = this.level.getChunkSource();
      LevelChunk chunk = chunks.getChunkNow(ChunkPos.getX(pos), ChunkPos.getZ(pos));
      if (chunk != null) {
         this.read.add(pos);
         this.known.remember(chunk, this.level.getSeaLevel());
      }
   }

   void close() {
      if (this.closed) {
         return;
      }

      this.closed = true;
      if (current == this) {
         current = null;
      }

      this.level.getServer().execute(this::step);
   }
}
