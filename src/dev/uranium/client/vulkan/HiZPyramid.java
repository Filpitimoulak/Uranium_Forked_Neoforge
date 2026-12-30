package dev.uranium.client.vulkan;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import java.nio.ByteBuffer;
import java.nio.LongBuffer;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.vulkan.KHRSynchronization2;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDependencyInfo;
import org.lwjgl.vulkan.VkImageCreateInfo;
import org.lwjgl.vulkan.VkImageMemoryBarrier2;
import org.lwjgl.vulkan.VkImageViewCreateInfo;
import org.lwjgl.vulkan.VkSamplerCreateInfo;
import org.lwjgl.vulkan.VkWriteDescriptorSet;
import org.lwjgl.vulkan.VkImageMemoryBarrier2.Buffer;

public final class HiZPyramid implements AutoCloseable {
   private static final String INIT_SPD_GLSL = "#version 460\nlayout(local_size_x = 16, local_size_y = 16) in;\nlayout(set = 0, binding = 0) uniform sampler2D depthTex;\nlayout(set = 0, binding = 1, r32f) uniform writeonly image2D dstMip0;\nlayout(set = 0, binding = 2, r32f) uniform writeonly image2D dstMip1;\nlayout(set = 0, binding = 3, r32f) uniform writeonly image2D dstMip2;\nlayout(set = 0, binding = 4, r32f) uniform writeonly image2D dstMip3;\nlayout(set = 0, binding = 5, r32f) uniform writeonly image2D dstMip4;\nlayout(push_constant) uniform Push {\n\tint srcWidth;\n\tint srcHeight;\n\tint dstWidth;\n\tint dstHeight;\n\tint mipCount;\n};\n\nshared float tile[16][16];\n\nvoid main() {\n\tivec2 lid = ivec2(gl_LocalInvocationID.xy);\n\tivec2 dst = ivec2(gl_GlobalInvocationID.xy);\n\tfloat minD = 1.0;\n\tif (dst.x < dstWidth && dst.y < dstHeight) {\n\t\tint x0 = (dst.x * srcWidth) / dstWidth;\n\t\tint x1 = min(srcWidth - 1, ((dst.x + 1) * srcWidth + dstWidth - 1) / dstWidth - 1);\n\t\tint y0 = (dst.y * srcHeight) / dstHeight;\n\t\tint y1 = min(srcHeight - 1, ((dst.y + 1) * srcHeight + dstHeight - 1) / dstHeight - 1);\n\t\tfor (int y = y0; y <= y1; y++) {\n\t\t\tfor (int x = x0; x <= x1; x++) {\n\t\t\t\tminD = min(minD, texelFetch(depthTex, ivec2(x, y), 0).r);\n\t\t\t}\n\t\t}\n\t\timageStore(dstMip0, dst, vec4(minD, 0.0, 0.0, 0.0));\n\t}\n\ttile[lid.y][lid.x] = minD;\n\tbarrier();\n\n\tif (mipCount <= 1) return;\n\tif ((lid.x & 1) == 0 && (lid.y & 1) == 0) {\n\t\tint w1 = max(1, dstWidth >> 1);\n\t\tint h1 = max(1, dstHeight >> 1);\n\t\tivec2 p1 = dst >> 1;\n\t\tfloat d = min(min(tile[lid.y][lid.x], tile[lid.y][lid.x + 1]),\n\t\t              min(tile[lid.y + 1][lid.x], tile[lid.y + 1][lid.x + 1]));\n\t\tif (p1.x < w1 && p1.y < h1) {\n\t\t\timageStore(dstMip1, p1, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t\ttile[lid.y][lid.x] = d;\n\t}\n\tbarrier();\n\n\tif (mipCount <= 2) return;\n\tif ((lid.x & 3) == 0 && (lid.y & 3) == 0) {\n\t\tint w2 = max(1, dstWidth >> 2);\n\t\tint h2 = max(1, dstHeight >> 2);\n\t\tivec2 p2 = dst >> 2;\n\t\tfloat d = min(min(tile[lid.y][lid.x], tile[lid.y][lid.x + 2]),\n\t\t              min(tile[lid.y + 2][lid.x], tile[lid.y + 2][lid.x + 2]));\n\t\tif (p2.x < w2 && p2.y < h2) {\n\t\t\timageStore(dstMip2, p2, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t\ttile[lid.y][lid.x] = d;\n\t}\n\tbarrier();\n\n\tif (mipCount <= 3) return;\n\tif ((lid.x & 7) == 0 && (lid.y & 7) == 0) {\n\t\tint w3 = max(1, dstWidth >> 3);\n\t\tint h3 = max(1, dstHeight >> 3);\n\t\tivec2 p3 = dst >> 3;\n\t\tfloat d = min(min(tile[lid.y][lid.x], tile[lid.y][lid.x + 4]),\n\t\t              min(tile[lid.y + 4][lid.x], tile[lid.y + 4][lid.x + 4]));\n\t\tif (p3.x < w3 && p3.y < h3) {\n\t\t\timageStore(dstMip3, p3, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t\ttile[lid.y][lid.x] = d;\n\t}\n\tbarrier();\n\n\tif (mipCount <= 4) return;\n\tif (lid.x == 0 && lid.y == 0) {\n\t\tint w4 = max(1, dstWidth >> 4);\n\t\tint h4 = max(1, dstHeight >> 4);\n\t\tivec2 p4 = ivec2(gl_WorkGroupID.xy);\n\t\tfloat d = min(min(tile[0][0], tile[0][8]), min(tile[8][0], tile[8][8]));\n\t\tif (p4.x < w4 && p4.y < h4) {\n\t\t\timageStore(dstMip4, p4, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t}\n}\n";
   private static final String REDUCE_SPD_GLSL = "#version 460\nlayout(local_size_x = 16, local_size_y = 16) in;\nlayout(set = 0, binding = 0, r32f) uniform readonly image2D srcMip;\nlayout(set = 0, binding = 1, r32f) uniform writeonly image2D dstMip0;\nlayout(set = 0, binding = 2, r32f) uniform writeonly image2D dstMip1;\nlayout(set = 0, binding = 3, r32f) uniform writeonly image2D dstMip2;\nlayout(set = 0, binding = 4, r32f) uniform writeonly image2D dstMip3;\nlayout(push_constant) uniform Push {\n\tint srcWidth;\n\tint srcHeight;\n\tint dstWidth;\n\tint dstHeight;\n\tint mipCount;\n};\n\nshared float tile[16][16];\n\nvoid main() {\n\tivec2 lid = ivec2(gl_LocalInvocationID.xy);\n\tivec2 dst = ivec2(gl_GlobalInvocationID.xy);\n\tivec2 maxSrc = ivec2(srcWidth - 1, srcHeight - 1);\n\tfloat d0 = 1.0;\n\tif (dst.x < dstWidth && dst.y < dstHeight) {\n\t\tivec2 s = dst * 2;\n\t\tfloat a = imageLoad(srcMip, min(s + ivec2(0, 0), maxSrc)).r;\n\t\tfloat b = imageLoad(srcMip, min(s + ivec2(1, 0), maxSrc)).r;\n\t\tfloat c = imageLoad(srcMip, min(s + ivec2(0, 1), maxSrc)).r;\n\t\tfloat e = imageLoad(srcMip, min(s + ivec2(1, 1), maxSrc)).r;\n\t\td0 = min(min(a, b), min(c, e));\n\t\timageStore(dstMip0, dst, vec4(d0, 0.0, 0.0, 0.0));\n\t}\n\ttile[lid.y][lid.x] = d0;\n\tbarrier();\n\n\tif (mipCount <= 1) return;\n\tif ((lid.x & 1) == 0 && (lid.y & 1) == 0) {\n\t\tint w1 = max(1, dstWidth >> 1);\n\t\tint h1 = max(1, dstHeight >> 1);\n\t\tivec2 p1 = dst >> 1;\n\t\tfloat d = min(min(tile[lid.y][lid.x], tile[lid.y][lid.x + 1]),\n\t\t              min(tile[lid.y + 1][lid.x], tile[lid.y + 1][lid.x + 1]));\n\t\tif (p1.x < w1 && p1.y < h1) {\n\t\t\timageStore(dstMip1, p1, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t\ttile[lid.y][lid.x] = d;\n\t}\n\tbarrier();\n\n\tif (mipCount <= 2) return;\n\tif ((lid.x & 3) == 0 && (lid.y & 3) == 0) {\n\t\tint w2 = max(1, dstWidth >> 2);\n\t\tint h2 = max(1, dstHeight >> 2);\n\t\tivec2 p2 = dst >> 2;\n\t\tfloat d = min(min(tile[lid.y][lid.x], tile[lid.y][lid.x + 2]),\n\t\t              min(tile[lid.y + 2][lid.x], tile[lid.y + 2][lid.x + 2]));\n\t\tif (p2.x < w2 && p2.y < h2) {\n\t\t\timageStore(dstMip2, p2, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t\ttile[lid.y][lid.x] = d;\n\t}\n\tbarrier();\n\n\tif (mipCount <= 3) return;\n\tif ((lid.x & 7) == 0 && (lid.y & 7) == 0) {\n\t\tint w3 = max(1, dstWidth >> 3);\n\t\tint h3 = max(1, dstHeight >> 3);\n\t\tivec2 p3 = dst >> 3;\n\t\tfloat d = min(min(tile[lid.y][lid.x], tile[lid.y][lid.x + 4]),\n\t\t              min(tile[lid.y + 4][lid.x], tile[lid.y + 4][lid.x + 4]));\n\t\tif (p3.x < w3 && p3.y < h3) {\n\t\t\timageStore(dstMip3, p3, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t}\n}\n";
   private final VulkanDevice device;
   private final int width;
   private final int height;
   private final int mipLevels;
   private final long vkImage;
   private final long allocation;
   private final long fullView;
   private final long[] mipViews;
   private boolean layoutInitialized;
   private boolean valid;
   private boolean closed;

   public HiZPyramid(VulkanDevice device, int screenWidth, int screenHeight, String label) {
      this.device = device;
      this.width = baseSize(screenWidth);
      this.height = baseSize(screenHeight);
      this.mipLevels = 1 + (31 - Integer.numberOfLeadingZeros(Math.max(this.width, this.height)));
      this.mipViews = new long[this.mipLevels];
      MemoryStack stack = MemoryStack.stackPush();

      try {
         VkImageCreateInfo imageInfo = VkImageCreateInfo.calloc(stack)
            .sType$Default()
            .imageType(1)
            .format(100)
            .mipLevels(this.mipLevels)
            .arrayLayers(1)
            .samples(1)
            .tiling(0)
            .usage(12)
            .sharingMode(0)
            .initialLayout(0);
         imageInfo.extent().set(this.width, this.height, 1);
         VmaAllocationCreateInfo allocInfo = VmaAllocationCreateInfo.calloc(stack).usage(7).preferredFlags(1);
         LongBuffer imgPtr = stack.callocLong(1);
         PointerBuffer allocPtr = stack.callocPointer(1);
         VulkanAccess.check(Vma.vmaCreateImage(device.vma(), imageInfo, allocInfo, imgPtr, allocPtr, null), "vmaCreateImage(" + label + ")");
         this.vkImage = imgPtr.get(0);
         this.allocation = allocPtr.get(0);
         device.instance().debug().setObjectName(device.vkDevice(), 10, this.vkImage, () -> label);
         this.fullView = createView(device, stack, this.vkImage, 0, this.mipLevels);

         for (int m = 0; m < this.mipLevels; m++) {
            this.mipViews[m] = createView(device, stack, this.vkImage, m, 1);
         }
      } catch (Throwable var12) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var11) {
               var12.addSuppressed(var11);
            }
         }

         throw var12;
      }

      if (stack != null) {
         stack.close();
      }
   }

   private static long createView(VulkanDevice device, MemoryStack stack, long image, int baseMip, int levelCount) {
      VkImageViewCreateInfo info = VkImageViewCreateInfo.calloc(stack).sType$Default().image(image).viewType(1).format(100);
      info.subresourceRange().aspectMask(1).baseMipLevel(baseMip).levelCount(levelCount).baseArrayLayer(0).layerCount(1);
      LongBuffer out = stack.callocLong(1);
      VulkanAccess.check(VK12.vkCreateImageView(device.vkDevice(), info, null, out), "vkCreateImageView(HiZ)");
      return out.get(0);
   }

   public static int prevPow2(int v) {
      return Integer.highestOneBit(Math.max(1, v));
   }

   public static int baseSize(int screenDim) {
      return prevPow2(Math.max(1, screenDim >> 1));
   }

   public boolean matches(int screenWidth, int screenHeight) {
      return this.width == baseSize(screenWidth) && this.height == baseSize(screenHeight);
   }

   public int width() {
      return this.width;
   }

   public int height() {
      return this.height;
   }

   public int mipLevels() {
      return this.mipLevels;
   }

   public long fullView() {
      return this.fullView;
   }

   public boolean isValid() {
      return this.valid;
   }

   public void invalidate() {
      this.valid = false;
   }

   private long mipViewClamped(int m) {
      return this.mipViews[Math.min(m, this.mipLevels - 1)];
   }

   public void ensureLayout(VkCommandBuffer cmd) {
      if (!this.layoutInitialized) {
         MemoryStack stack = MemoryStack.stackPush();

         try {
            Buffer transition = VkImageMemoryBarrier2.calloc(1, stack).sType$Default();
            transition.srcStageMask(1L)
               .srcAccessMask(0L)
               .dstStageMask(2048L)
               .dstAccessMask(21474836480L)
               .oldLayout(0)
               .newLayout(1)
               .srcQueueFamilyIndex(-1)
               .dstQueueFamilyIndex(-1)
               .image(this.vkImage);
            transition.subresourceRange().aspectMask(1).baseMipLevel(0).levelCount(this.mipLevels).baseArrayLayer(0).layerCount(1);
            VkDependencyInfo dep = VkDependencyInfo.calloc(stack).sType$Default().pImageMemoryBarriers(transition);
            KHRSynchronization2.vkCmdPipelineBarrier2KHR(cmd, dep);
            this.layoutInitialized = true;
         } catch (Throwable var6) {
            if (stack != null) {
               try {
                  stack.close();
               } catch (Throwable var5) {
                  var6.addSuppressed(var5);
               }
            }

            throw var6;
         }

         if (stack != null) {
            stack.close();
         }
      }
   }

   public void build(VkCommandBuffer cmd, HiZPyramid.Pipelines pipelines, long depthImageView, int depthWidth, int depthHeight) {
      this.ensureLayout(cmd);
      MemoryStack stack = MemoryStack.stackPush();

      try {
         int initMips = Math.min(5, this.mipLevels);
         long initSet = pipelines.init.allocateDescriptorSet(stack);
         org.lwjgl.vulkan.VkWriteDescriptorSet.Buffer initWrites = VkWriteDescriptorSet.calloc(6, stack);
         ComputePipeline.writeCombinedImageSampler((VkWriteDescriptorSet)initWrites.get(0), stack, initSet, 0, pipelines.sampler, depthImageView);

         for (int i = 0; i < 5; i++) {
            ComputePipeline.writeStorageImage((VkWriteDescriptorSet)initWrites.get(1 + i), stack, initSet, 1 + i, this.mipViewClamped(i));
         }

         pipelines.init.updateDescriptorSets(initWrites);
         pipelines.init.bind(cmd, stack, initSet);
         ByteBuffer push = stack.malloc(20);
         push.putInt(0, depthWidth).putInt(4, depthHeight).putInt(8, this.width).putInt(12, this.height).putInt(16, initMips);
         pipelines.init.pushConstants(cmd, push);
         ComputePipeline.dispatch2D(cmd, this.width, this.height, 16, 16);
         int built = initMips;

         while (built < this.mipLevels) {
            VulkanAccess.barrier(cmd, stack, 2048L, 17179869184L, 2048L, 8589934592L);
            int srcMip = built - 1;
            int srcW = Math.max(1, this.width >> srcMip);
            int srcH = Math.max(1, this.height >> srcMip);
            int dstW = Math.max(1, this.width >> built);
            int dstH = Math.max(1, this.height >> built);
            int batch = Math.min(4, this.mipLevels - built);
            long redSet = pipelines.reduce.allocateDescriptorSet(stack);
            org.lwjgl.vulkan.VkWriteDescriptorSet.Buffer redWrites = VkWriteDescriptorSet.calloc(5, stack);
            ComputePipeline.writeStorageImage((VkWriteDescriptorSet)redWrites.get(0), stack, redSet, 0, this.mipViews[srcMip]);

            for (int i = 0; i < 4; i++) {
               ComputePipeline.writeStorageImage((VkWriteDescriptorSet)redWrites.get(1 + i), stack, redSet, 1 + i, this.mipViewClamped(built + i));
            }

            pipelines.reduce.updateDescriptorSets(redWrites);
            pipelines.reduce.bind(cmd, stack, redSet);
            push.putInt(0, srcW).putInt(4, srcH).putInt(8, dstW).putInt(12, dstH).putInt(16, batch);
            pipelines.reduce.pushConstants(cmd, push);
            ComputePipeline.dispatch2D(cmd, dstW, dstH, 16, 16);
            built += batch;
         }

         VulkanAccess.barrier(cmd, stack, 2048L, 17179869184L, 2048L, 4294967296L);
      } catch (Throwable var25) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var24) {
               var25.addSuppressed(var24);
            }
         }

         throw var25;
      }

      if (stack != null) {
         stack.close();
      }

      this.valid = true;
   }

   @Override
   public void close() {
      if (!this.closed) {
         this.closed = true;
         long vma = this.device.vma();
         long img = this.vkImage;
         long alloc = this.allocation;
         long full = this.fullView;
         long[] mips = (long[])this.mipViews.clone();
         this.device.createCommandEncoder().queueForDestroy(() -> {
            VK12.vkDestroyImageView(this.device.vkDevice(), full, null);

            for (long mv : mips) {
               if (mv != 0L) {
                  VK12.vkDestroyImageView(this.device.vkDevice(), mv, null);
               }
            }

            Vma.vmaDestroyImage(vma, img, alloc);
         });
      }
   }

   public static final class Pipelines implements AutoCloseable {
      final VulkanDevice device;
      final ComputePipeline init;
      final ComputePipeline reduce;
      final long sampler;
      private boolean closed;

      public Pipelines(VulkanDevice device) {
         this.device = device;
         this.init = new ComputePipeline(
            device,
            "uranium_hiz_spd_init.comp",
            "#version 460\nlayout(local_size_x = 16, local_size_y = 16) in;\nlayout(set = 0, binding = 0) uniform sampler2D depthTex;\nlayout(set = 0, binding = 1, r32f) uniform writeonly image2D dstMip0;\nlayout(set = 0, binding = 2, r32f) uniform writeonly image2D dstMip1;\nlayout(set = 0, binding = 3, r32f) uniform writeonly image2D dstMip2;\nlayout(set = 0, binding = 4, r32f) uniform writeonly image2D dstMip3;\nlayout(set = 0, binding = 5, r32f) uniform writeonly image2D dstMip4;\nlayout(push_constant) uniform Push {\n\tint srcWidth;\n\tint srcHeight;\n\tint dstWidth;\n\tint dstHeight;\n\tint mipCount;\n};\n\nshared float tile[16][16];\n\nvoid main() {\n\tivec2 lid = ivec2(gl_LocalInvocationID.xy);\n\tivec2 dst = ivec2(gl_GlobalInvocationID.xy);\n\tfloat minD = 1.0;\n\tif (dst.x < dstWidth && dst.y < dstHeight) {\n\t\tint x0 = (dst.x * srcWidth) / dstWidth;\n\t\tint x1 = min(srcWidth - 1, ((dst.x + 1) * srcWidth + dstWidth - 1) / dstWidth - 1);\n\t\tint y0 = (dst.y * srcHeight) / dstHeight;\n\t\tint y1 = min(srcHeight - 1, ((dst.y + 1) * srcHeight + dstHeight - 1) / dstHeight - 1);\n\t\tfor (int y = y0; y <= y1; y++) {\n\t\t\tfor (int x = x0; x <= x1; x++) {\n\t\t\t\tminD = min(minD, texelFetch(depthTex, ivec2(x, y), 0).r);\n\t\t\t}\n\t\t}\n\t\timageStore(dstMip0, dst, vec4(minD, 0.0, 0.0, 0.0));\n\t}\n\ttile[lid.y][lid.x] = minD;\n\tbarrier();\n\n\tif (mipCount <= 1) return;\n\tif ((lid.x & 1) == 0 && (lid.y & 1) == 0) {\n\t\tint w1 = max(1, dstWidth >> 1);\n\t\tint h1 = max(1, dstHeight >> 1);\n\t\tivec2 p1 = dst >> 1;\n\t\tfloat d = min(min(tile[lid.y][lid.x], tile[lid.y][lid.x + 1]),\n\t\t              min(tile[lid.y + 1][lid.x], tile[lid.y + 1][lid.x + 1]));\n\t\tif (p1.x < w1 && p1.y < h1) {\n\t\t\timageStore(dstMip1, p1, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t\ttile[lid.y][lid.x] = d;\n\t}\n\tbarrier();\n\n\tif (mipCount <= 2) return;\n\tif ((lid.x & 3) == 0 && (lid.y & 3) == 0) {\n\t\tint w2 = max(1, dstWidth >> 2);\n\t\tint h2 = max(1, dstHeight >> 2);\n\t\tivec2 p2 = dst >> 2;\n\t\tfloat d = min(min(tile[lid.y][lid.x], tile[lid.y][lid.x + 2]),\n\t\t              min(tile[lid.y + 2][lid.x], tile[lid.y + 2][lid.x + 2]));\n\t\tif (p2.x < w2 && p2.y < h2) {\n\t\t\timageStore(dstMip2, p2, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t\ttile[lid.y][lid.x] = d;\n\t}\n\tbarrier();\n\n\tif (mipCount <= 3) return;\n\tif ((lid.x & 7) == 0 && (lid.y & 7) == 0) {\n\t\tint w3 = max(1, dstWidth >> 3);\n\t\tint h3 = max(1, dstHeight >> 3);\n\t\tivec2 p3 = dst >> 3;\n\t\tfloat d = min(min(tile[lid.y][lid.x], tile[lid.y][lid.x + 4]),\n\t\t              min(tile[lid.y + 4][lid.x], tile[lid.y + 4][lid.x + 4]));\n\t\tif (p3.x < w3 && p3.y < h3) {\n\t\t\timageStore(dstMip3, p3, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t\ttile[lid.y][lid.x] = d;\n\t}\n\tbarrier();\n\n\tif (mipCount <= 4) return;\n\tif (lid.x == 0 && lid.y == 0) {\n\t\tint w4 = max(1, dstWidth >> 4);\n\t\tint h4 = max(1, dstHeight >> 4);\n\t\tivec2 p4 = ivec2(gl_WorkGroupID.xy);\n\t\tfloat d = min(min(tile[0][0], tile[0][8]), min(tile[8][0], tile[8][8]));\n\t\tif (p4.x < w4 && p4.y < h4) {\n\t\t\timageStore(dstMip4, p4, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t}\n}\n",
            new ComputePipeline.Binding[]{
               new ComputePipeline.Binding(0, 1),
               new ComputePipeline.Binding(1, 3),
               new ComputePipeline.Binding(2, 3),
               new ComputePipeline.Binding(3, 3),
               new ComputePipeline.Binding(4, 3),
               new ComputePipeline.Binding(5, 3)
            },
            20,
            8
         );
         this.reduce = new ComputePipeline(
            device,
            "uranium_hiz_spd_reduce.comp",
            "#version 460\nlayout(local_size_x = 16, local_size_y = 16) in;\nlayout(set = 0, binding = 0, r32f) uniform readonly image2D srcMip;\nlayout(set = 0, binding = 1, r32f) uniform writeonly image2D dstMip0;\nlayout(set = 0, binding = 2, r32f) uniform writeonly image2D dstMip1;\nlayout(set = 0, binding = 3, r32f) uniform writeonly image2D dstMip2;\nlayout(set = 0, binding = 4, r32f) uniform writeonly image2D dstMip3;\nlayout(push_constant) uniform Push {\n\tint srcWidth;\n\tint srcHeight;\n\tint dstWidth;\n\tint dstHeight;\n\tint mipCount;\n};\n\nshared float tile[16][16];\n\nvoid main() {\n\tivec2 lid = ivec2(gl_LocalInvocationID.xy);\n\tivec2 dst = ivec2(gl_GlobalInvocationID.xy);\n\tivec2 maxSrc = ivec2(srcWidth - 1, srcHeight - 1);\n\tfloat d0 = 1.0;\n\tif (dst.x < dstWidth && dst.y < dstHeight) {\n\t\tivec2 s = dst * 2;\n\t\tfloat a = imageLoad(srcMip, min(s + ivec2(0, 0), maxSrc)).r;\n\t\tfloat b = imageLoad(srcMip, min(s + ivec2(1, 0), maxSrc)).r;\n\t\tfloat c = imageLoad(srcMip, min(s + ivec2(0, 1), maxSrc)).r;\n\t\tfloat e = imageLoad(srcMip, min(s + ivec2(1, 1), maxSrc)).r;\n\t\td0 = min(min(a, b), min(c, e));\n\t\timageStore(dstMip0, dst, vec4(d0, 0.0, 0.0, 0.0));\n\t}\n\ttile[lid.y][lid.x] = d0;\n\tbarrier();\n\n\tif (mipCount <= 1) return;\n\tif ((lid.x & 1) == 0 && (lid.y & 1) == 0) {\n\t\tint w1 = max(1, dstWidth >> 1);\n\t\tint h1 = max(1, dstHeight >> 1);\n\t\tivec2 p1 = dst >> 1;\n\t\tfloat d = min(min(tile[lid.y][lid.x], tile[lid.y][lid.x + 1]),\n\t\t              min(tile[lid.y + 1][lid.x], tile[lid.y + 1][lid.x + 1]));\n\t\tif (p1.x < w1 && p1.y < h1) {\n\t\t\timageStore(dstMip1, p1, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t\ttile[lid.y][lid.x] = d;\n\t}\n\tbarrier();\n\n\tif (mipCount <= 2) return;\n\tif ((lid.x & 3) == 0 && (lid.y & 3) == 0) {\n\t\tint w2 = max(1, dstWidth >> 2);\n\t\tint h2 = max(1, dstHeight >> 2);\n\t\tivec2 p2 = dst >> 2;\n\t\tfloat d = min(min(tile[lid.y][lid.x], tile[lid.y][lid.x + 2]),\n\t\t              min(tile[lid.y + 2][lid.x], tile[lid.y + 2][lid.x + 2]));\n\t\tif (p2.x < w2 && p2.y < h2) {\n\t\t\timageStore(dstMip2, p2, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t\ttile[lid.y][lid.x] = d;\n\t}\n\tbarrier();\n\n\tif (mipCount <= 3) return;\n\tif ((lid.x & 7) == 0 && (lid.y & 7) == 0) {\n\t\tint w3 = max(1, dstWidth >> 3);\n\t\tint h3 = max(1, dstHeight >> 3);\n\t\tivec2 p3 = dst >> 3;\n\t\tfloat d = min(min(tile[lid.y][lid.x], tile[lid.y][lid.x + 4]),\n\t\t              min(tile[lid.y + 4][lid.x], tile[lid.y + 4][lid.x + 4]));\n\t\tif (p3.x < w3 && p3.y < h3) {\n\t\t\timageStore(dstMip3, p3, vec4(d, 0.0, 0.0, 0.0));\n\t\t}\n\t}\n}\n",
            new ComputePipeline.Binding[]{
               new ComputePipeline.Binding(0, 3),
               new ComputePipeline.Binding(1, 3),
               new ComputePipeline.Binding(2, 3),
               new ComputePipeline.Binding(3, 3),
               new ComputePipeline.Binding(4, 3)
            },
            20,
            16
         );
         MemoryStack stack = MemoryStack.stackPush();

         try {
            LongBuffer out = stack.callocLong(1);
            VkSamplerCreateInfo info = VkSamplerCreateInfo.calloc(stack)
               .sType$Default()
               .magFilter(0)
               .minFilter(0)
               .mipmapMode(0)
               .addressModeU(2)
               .addressModeV(2)
               .addressModeW(2)
               .minLod(0.0F)
               .maxLod(16.0F);
            VulkanAccess.check(VK12.vkCreateSampler(device.vkDevice(), info, null, out), "vkCreateSampler(HiZ)");
            this.sampler = out.get(0);
         } catch (Throwable var6) {
            if (stack != null) {
               try {
                  stack.close();
               } catch (Throwable var5) {
                  var6.addSuppressed(var5);
               }
            }

            throw var6;
         }

         if (stack != null) {
            stack.close();
         }
      }

      public void beginFrame(long frameIndex) {
         this.init.beginFrame(frameIndex);
         this.reduce.beginFrame(frameIndex);
      }

      public long sampler() {
         return this.sampler;
      }

      @Override
      public void close() {
         if (!this.closed) {
            this.closed = true;
            this.init.close();
            this.reduce.close();
            long s = this.sampler;
            this.device.createCommandEncoder().queueForDestroy(() -> VK12.vkDestroySampler(this.device.vkDevice(), s, null));
         }
      }
   }
}
