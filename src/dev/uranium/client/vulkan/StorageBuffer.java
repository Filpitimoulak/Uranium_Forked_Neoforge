package dev.uranium.client.vulkan;

import com.mojang.renderpearl.backend.vulkan.Destroyable;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import java.nio.ByteBuffer;
import java.nio.LongBuffer;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.vulkan.VkBufferCreateInfo;

public final class StorageBuffer implements AutoCloseable {
   public static final int DEFAULT_USAGE = 291;
   private final VulkanDevice device;
   private final long vkBuffer;
   private final long allocation;
   private final long size;
   private final long mappedAddress;
   private boolean closed;

   private StorageBuffer(VulkanDevice device, long size, int usage, boolean hostVisible, boolean readback, String label) {
      this.device = device;
      this.size = Math.max(16L, size);
      MemoryStack stack = MemoryStack.stackPush();

      try {
         VkBufferCreateInfo info = VkBufferCreateInfo.calloc(stack).sType$Default();
         info.size(this.size);
         info.usage(usage);
         info.sharingMode(0);
         VmaAllocationCreateInfo alloc = VmaAllocationCreateInfo.calloc(stack);
         alloc.usage(7);
         if (hostVisible) {
            alloc.requiredFlags(6);
            alloc.flags(readback ? 2048 : 1024);
         } else {
            alloc.preferredFlags(1);
         }

         LongBuffer bufPtr = stack.callocLong(1);
         PointerBuffer allocPtr = stack.callocPointer(1);
         VulkanAccess.check(Vma.vmaCreateBuffer(device.vma(), info, alloc, bufPtr, allocPtr, null), "vmaCreateBuffer(" + label + ")");
         this.vkBuffer = bufPtr.get(0);
         this.allocation = allocPtr.get(0);
         if (label != null) {
            device.instance().debug().setObjectName(device.vkDevice(), 9, this.vkBuffer, () -> label);
         }

         if (hostVisible) {
            PointerBuffer mapped = stack.callocPointer(1);
            VulkanAccess.check(Vma.vmaMapMemory(device.vma(), this.allocation, mapped), "vmaMapMemory(" + label + ")");
            this.mappedAddress = mapped.get(0);
         } else {
            this.mappedAddress = 0L;
         }
      } catch (Throwable var15) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var14) {
               var15.addSuppressed(var14);
            }
         }

         throw var15;
      }

      if (stack != null) {
         stack.close();
      }
   }

   public static StorageBuffer deviceLocal(VulkanDevice device, long size, String label) {
      return new StorageBuffer(device, size, 291, false, false, label);
   }

   /** Also an index buffer. */
   public static StorageBuffer indices(VulkanDevice device, long size, String label) {
      return new StorageBuffer(device, size, 291 | 64, false, false, label);
   }

   public static StorageBuffer hostVisible(VulkanDevice device, long size, String label) {
      return new StorageBuffer(device, size, 291, true, false, label);
   }

   public static StorageBuffer hostReadback(VulkanDevice device, long size, String label) {
      return new StorageBuffer(device, size, 291, true, true, label);
   }

   public long vkBuffer() {
      return this.vkBuffer;
   }

   public long size() {
      return this.size;
   }

   public long address() {
      if (this.mappedAddress == 0L) {
         throw new IllegalStateException("Buffer is not host-visible");
      } else {
         return this.mappedAddress;
      }
   }

   public ByteBuffer asByteBuffer() {
      return MemoryUtil.memByteBuffer(this.address(), (int)this.size);
   }

   public void copyFrom(long srcAddress, long byteOffset, long bytes) {
      if (byteOffset + bytes > this.size) {
         throw new IllegalArgumentException("Write exceeds buffer size (" + (byteOffset + bytes) + " > " + this.size + ")");
      }

      MemoryUtil.memCopy(srcAddress, this.address() + byteOffset, bytes);
   }

   @Override
   public void close() {
      if (!this.closed) {
         this.closed = true;
         long vma = this.device.vma();
         long buf = this.vkBuffer;
         long alloc = this.allocation;
         boolean mapped = this.mappedAddress != 0L;
         Destroyable destroy = () -> {
            if (mapped) {
               Vma.vmaUnmapMemory(vma, alloc);
            }

            Vma.vmaDestroyBuffer(vma, buf, alloc);
         };
         this.device.createCommandEncoder().queueForDestroy(destroy);
      }
   }
}
