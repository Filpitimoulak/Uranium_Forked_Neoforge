package dev.uranium.client.distant;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import dev.uranium.distant.LandQuads;
import dev.uranium.distant.LandView;
import dev.uranium.distant.Pages;
import dev.uranium.Uranium;
import dev.uranium.client.vulkan.VulkanAccess;
import java.nio.ByteBuffer;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class LandMemory implements AutoCloseable {
   static final int PAGE = 128;
   static final int MAX_MEGABYTES = 1024;
   static final int MIN_MEGABYTES = 128;
   static final int DEFAULT_UNKNOWN_VRAM_MB = 512;
   private static final int QUAD_BYTES = 8;
   private static final int MOST_PAGES = 2047;
   private static final int USAGE = 280;
   private static final int FIRST_SIZE = 4096;
   private static final int MOST_MEGABYTES = 1024;
   /** What stays free on the card for everybody else, in megabytes, when the land takes more than its usual share. */
   private static final int RESERVE = 1024;
   private final int limit;
   private final boolean isFixed;
   private int budgetMegabytes;
   private int most;
   private final Pages free;
   private GpuBuffer quads;
   private GpuBuffer places;
   /** The same as in places. */
   private int[] known;

   LandMemory(int megabytes) {
      this(megabytes, true);
   }

   /** isFixed: never more than that. Otherwise it may grow further when the card says that it has room. */
   LandMemory(int megabytes, boolean isFixed) {
      this.isFixed = isFixed;
      this.budgetMegabytes = Math.clamp(megabytes, 128, 1024);
      this.limit = Math.min(MOST_MEGABYTES << 10, RenderSystem.getDevice().getDeviceInfo().limits().maxTexelBufferElements() / 128);
      this.most = Math.min(this.limit, (int)(((long)this.budgetMegabytes << 20) / 1024L));
      int first = Math.min(4096, this.most);
      this.free = new Pages(first);
      this.quads = create("Distant land", first * 1024L);
      this.places = create("Places of distant land", first * 8L);
      this.known = new int[2 * first];
   }

   static int budgetMegabytes(long deviceLocalMB, @Nullable Integer overrideMB) {
      if (overrideMB != null) {
         return Math.clamp(overrideMB.intValue(), 128, 1024);
      } else {
         return deviceLocalMB <= 0L ? 512 : Math.clamp(deviceLocalMB / 8L, 128, 1024);
      }
   }

   int budgetMegabytes() {
      return this.budgetMegabytes;
   }

   private static GpuBuffer create(String name, long size) {
      return RenderSystem.getDevice().createBuffer(() -> name, 280, size);
   }

   static int pages(int quads) {
      return (quads + 128 - 1) / 128;
   }

   /** With its picture, which lies at the end of its last page. */
   static int pages(LandQuads land) {
      return pages(land.count() + land.extra());
   }

   int add(LandQuads land, int tileX, int tileZ, int level) {
      int count = pages(land);

      int first;
      for (first = this.free.take(count); first < 0; first = this.free.take(count)) {
         if (!this.grow()) {
            return -1;
         }
      }

      ByteBuffer data = MemoryUtil.memAlloc(Math.max(Math.max(land.count(), land.extra()), count) * 8);

      try {
         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

         for (int i = 0; i < land.count(); i++) {
            data.putLong(i * 8, land.quad(i));
         }

         encoder.writeToBuffer(this.quads.slice(first * 128L * 8L, land.count() * 8L), data.slice(0, land.count() * 8).order(data.order()));

         for (int i = 0; i < count; i++) {
            data.putInt(i * 8, tileX << 5 | level);
            // The upper bits say after how many pages the picture ends. 0: there is none.
            data.putInt(i * 8 + 4, tileZ & 0x1FFFFF | (land.extra() == 0 || count > MOST_PAGES ? 0 : count - i << 21));
         }

         data.asIntBuffer().get(this.known, 2 * first, 2 * count);
         encoder.writeToBuffer(this.places.slice(first * 8L, count * 8L), data.slice(0, count * 8).order(data.order()));
         if (land.extra() != 0) {
            for (int i = 0; i < land.extra(); i++) {
               data.putLong(i * 8, land.picture(i));
            }

            encoder.writeToBuffer(
               this.quads.slice(((first + count) * 128L - land.extra()) * 8L, land.extra() * 8L), data.slice(0, land.extra() * 8).order(data.order())
            );
         }
      } finally {
         MemoryUtil.memFree(data);
      }

      return first;
   }

   /** Writes the start of a change into what the shader knows of a piece, see SoftChanges.code. 0 takes it out again. */
   void mark(LandPiece piece, int code) {
      int count = pages(piece.shape);
      int place = LandView.tileX(piece.key) << 5 | LandView.level(piece.key);
      ByteBuffer data = MemoryUtil.memAlloc(count * 8);

      try {
         for (int i = 0; i < count; i++) {
            // The number of the tile needs no more than 21 bits, and 5 are its level.
            this.known[2 * (piece.first + i)] = code == 0 ? place : place & 0x3FFFFFF | code << 26;
         }

         data.asIntBuffer().put(this.known, 2 * piece.first, 2 * count);
         RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.places.slice(piece.first * 8L, count * 8L), data);
      } finally {
         MemoryUtil.memFree(data);
      }
   }

   private boolean grow() {
      int size = this.free.size();
      // Asking the card only makes sense while the answer can change something.
      if (size >= this.most && (this.isFixed || this.most >= this.limit || !this.takeMore(VulkanAccess.freeMemoryMB()))) {
         return false;
      }

      // The last step takes what is left of the budget, also when that isn't twice as much: 768 MB used to end at 512.
      int larger = Math.min(size * 2, this.most);
      this.quads = copy(this.quads, "Distant land", larger * 1024L);
      this.places = copy(this.places, "Places of distant land", larger * 8L);
      this.known = Arrays.copyOf(this.known, 2 * larger);
      this.free.grow(larger);
      return true;
   }

   /** The old buffer goes only when the card is done with it, so for a moment both are there. */
   boolean takeMore(long freeMegabytes) {
      if (this.isFixed || this.most >= this.limit || freeMegabytes < (this.limit >> 10) + RESERVE) {
         return false;
      }

      this.most = this.limit;
      Uranium.LOGGER.info("Distant land may take {} MB instead of {}, the card has {} MB free", this.limit >> 10, this.budgetMegabytes, freeMegabytes);
      this.budgetMegabytes = this.limit >> 10;
      return true;
   }

   private static GpuBuffer copy(GpuBuffer old, String name, long size) {
      GpuBuffer larger = create(name, size);
      RenderSystem.getDevice().createCommandEncoder().copyToBuffer(old.slice(), larger.slice(0L, old.size()));
      old.close();
      return larger;
   }

   void remove(int first, LandQuads land) {
      this.free.give(first, pages(land));
   }

   GpuBuffer quads() {
      return this.quads;
   }

   GpuBuffer places() {
      return this.places;
   }

   // Far enough from full, so that a step to finer land doesn't fill it again.
   boolean isRoomyWith(int pages) {
      // A step finer needs up to 1.8 times as much.
      return pages < this.most * 0.45;
   }

   int usedMegabytes() {
      return (int)(this.free.used() * 128L * 8L >> 20);
   }

   @Override
   public void close() {
      this.quads.close();
      this.places.close();
   }
}
