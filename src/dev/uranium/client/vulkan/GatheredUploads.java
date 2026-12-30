package dev.uranium.client.vulkan;

/**
 * The game lets the whole card wait after every single upload. Uploads that have nothing to do with each other can run side by side,
 * one wait behind the last of them is enough. This remembers which bytes the uploads since the last wait read and write.
 */
public final class GatheredUploads {
   /** With more than this the search costs more than another wait. */
   private static final int MOST = 64;
   private final long[] buffers = new long[MOST * 2];
   private final long[] starts = new long[MOST * 2];
   private final long[] ends = new long[MOST * 2];
   private final boolean[] written = new boolean[MOST * 2];
   private int count;

   /** A wait is still owed. */
   public boolean isWaiting() {
      return this.count > 0;
   }

   /** Nobody may read what another upload writes, and nobody may write what another one reads or writes. */
   public boolean isFree(long buffer, long start, long length, boolean write) {
      if (this.count + 2 > this.buffers.length) {
         return false;
      }

      for (int i = 0; i < this.count; i++) {
         if (this.buffers[i] == buffer && start < this.ends[i] && this.starts[i] < start + length && (write || this.written[i])) {
            return false;
         }
      }

      return true;
   }

   public void add(long buffer, long start, long length, boolean write) {
      this.buffers[this.count] = buffer;
      this.starts[this.count] = start;
      this.ends[this.count] = start + length;
      this.written[this.count++] = write;
   }

   public void clear() {
      this.count = 0;
   }
}
