package dev.uranium.client.vulkan;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanQueryPool;
import java.util.OptionalLong;
import org.lwjgl.vulkan.KHRSynchronization2;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkCommandBuffer;

public final class ComputeTimer implements AutoCloseable {
   private static final int RING_SLOTS = 4;
   private final VulkanDevice device;
   private final VulkanQueryPool pool;
   private final int pairs;
   private final double[] smoothedMicros;
   private final boolean[] written;
   private int slot;
   private boolean closed;

   public ComputeTimer(VulkanDevice device, int pairs) {
      this.device = device;
      this.pairs = pairs;
      this.pool = (VulkanQueryPool)device.createTimestampQueryPool(4 * pairs * 2);
      this.smoothedMicros = new double[pairs];
      this.written = new boolean[4 * pairs];
   }

   public void nextFrame() {
      this.slot = (this.slot + 1) % 4;
      int base = this.slot * this.pairs * 2;
      double periodUs = this.device.getDeviceInfo().timestampPeriod() / 1000.0;

      for (int i = 0; i < this.pairs; i++) {
         int flagIdx = this.slot * this.pairs + i;
         if (this.written[flagIdx]) {
            this.written[flagIdx] = false;
            OptionalLong[] vals = this.pool.getValues(base + i * 2, 2);
            if (vals[0].isPresent() && vals[1].isPresent() && vals[1].getAsLong() >= vals[0].getAsLong()) {
               double us = (vals[1].getAsLong() - vals[0].getAsLong()) * periodUs;
               this.smoothedMicros[i] = this.smoothedMicros[i] == 0.0 ? us : this.smoothedMicros[i] * 0.9 + us * 0.1;
            }
         }
      }
   }

   public void begin(VkCommandBuffer cmd, int pairIndex) {
      int query = this.slot * this.pairs * 2 + pairIndex * 2;
      VK12.vkResetQueryPool(this.device.vkDevice(), this.pool.vkQueryPool(), query, 2);
      KHRSynchronization2.vkCmdWriteTimestamp2KHR(cmd, 1L, this.pool.vkQueryPool(), query);
   }

   public void end(VkCommandBuffer cmd, int pairIndex) {
      int query = this.slot * this.pairs * 2 + pairIndex * 2 + 1;
      KHRSynchronization2.vkCmdWriteTimestamp2KHR(cmd, 2048L, this.pool.vkQueryPool(), query);
      this.written[this.slot * this.pairs + pairIndex] = true;
   }

   public double micros(int pairIndex) {
      return this.smoothedMicros[pairIndex];
   }

   @Override
   public void close() {
      if (!this.closed) {
         this.closed = true;
         this.pool.close();
      }
   }
}
