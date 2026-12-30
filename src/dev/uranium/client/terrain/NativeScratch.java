package dev.uranium.client.terrain;

import java.lang.ref.Cleaner;
import org.lwjgl.system.MemoryUtil;

final class NativeScratch {
   private static final Cleaner CLEANER = Cleaner.create();
   private final NativeScratch.Memory memory = new NativeScratch.Memory();
   private long capacity;

   NativeScratch() {
      CLEANER.register(this, this.memory);
   }

   long address() {
      return this.memory.address;
   }

   long ensure(long bytes) {
      if (bytes > this.capacity) {
         long newCapacity = Math.max(bytes, Math.max(65536L, this.capacity * 2L));
         this.memory.address = MemoryUtil.nmemReallocChecked(this.memory.address, newCapacity);
         this.capacity = newCapacity;
      }

      return this.memory.address;
   }

   // Freed when nothing holds the scratch any more, like after the end of its thread.
   private static final class Memory implements Runnable {
      private long address;

      @Override
      public void run() {
         MemoryUtil.nmemFree(this.address);
         this.address = 0L;
      }
   }
}
