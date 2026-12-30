package dev.uranium.client.vulkan;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import java.nio.ByteBuffer;
import java.nio.LongBuffer;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.shaderc.Shaderc;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkComputePipelineCreateInfo;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkDescriptorPoolCreateInfo;
import org.lwjgl.vulkan.VkDescriptorPoolSize;
import org.lwjgl.vulkan.VkDescriptorSetAllocateInfo;
import org.lwjgl.vulkan.VkDescriptorSetLayoutBinding;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPipelineLayoutCreateInfo;
import org.lwjgl.vulkan.VkPushConstantRange;
import org.lwjgl.vulkan.VkShaderModuleCreateInfo;
import org.lwjgl.vulkan.VkWriteDescriptorSet;
import org.lwjgl.vulkan.VkDescriptorSetLayoutBinding.Buffer;

public final class ComputePipeline implements AutoCloseable {
   private static final int RING_SLOTS = 4;
   // Compiling takes long, and the same few programs are needed again for every level. Descriptor pools are not shared.
   private static final Map<String, ComputePipeline.Compiled> COMPILED = new HashMap<>();
   private final VulkanDevice device;
   private final long descriptorSetLayout;
   private final long pipelineLayout;
   private final long pipeline;
   private final long[] descriptorPools = new long[4];
   private final int pushConstantBytes;
   private final ComputePipeline.FrameSlotRing ring = new ComputePipeline.FrameSlotRing(4);
   private boolean closed;

   public ComputePipeline(VulkanDevice device, String name, String glslSource, ComputePipeline.Binding[] bindings, int pushConstantBytes, int maxSetsPerFrame) {
      this.device = device;
      this.pushConstantBytes = pushConstantBytes;
      ComputePipeline.Compiled compiled = compiled(device, name, glslSource, bindings, pushConstantBytes);
      this.descriptorSetLayout = compiled.descriptorSetLayout;
      this.pipelineLayout = compiled.pipelineLayout;
      this.pipeline = compiled.pipeline;
      VkDevice vkDevice = device.vkDevice();

      try (MemoryStack stack = MemoryStack.stackPush()) {
         LongBuffer out = stack.callocLong(1);
         int sets = Math.max(1, maxSetsPerFrame);
         int storageBuffers = 0;
         int storageImages = 0;
         int combinedSamplers = 0;
         int texelBuffers = 0;

         for (ComputePipeline.Binding b : bindings) {
            switch (b.descriptorType()) {
               case 1:
                  combinedSamplers++;
                  break;
               case 3:
                  storageImages++;
                  break;
               case 4:
                  texelBuffers++;
                  break;
               case 7:
                  storageBuffers++;
                  break;
               default:
                  throw new IllegalArgumentException("Unsupported compute descriptor type: " + b.descriptorType());
            }
         }

         int types = (storageBuffers > 0 ? 1 : 0) + (storageImages > 0 ? 1 : 0) + (combinedSamplers > 0 ? 1 : 0) + (texelBuffers > 0 ? 1 : 0);
         org.lwjgl.vulkan.VkDescriptorPoolSize.Buffer poolSizes = VkDescriptorPoolSize.calloc(Math.max(1, types), stack);
         int idx = 0;
         if (storageBuffers > 0) {
            ((VkDescriptorPoolSize)poolSizes.get(idx++)).type(7).descriptorCount(storageBuffers * sets);
         }

         if (storageImages > 0) {
            ((VkDescriptorPoolSize)poolSizes.get(idx++)).type(3).descriptorCount(storageImages * sets);
         }

         if (combinedSamplers > 0) {
            ((VkDescriptorPoolSize)poolSizes.get(idx++)).type(1).descriptorCount(combinedSamplers * sets);
         }

         if (texelBuffers > 0) {
            ((VkDescriptorPoolSize)poolSizes.get(idx++)).type(4).descriptorCount(texelBuffers * sets);
         }

         if (types == 0) {
            ((VkDescriptorPoolSize)poolSizes.get(0)).type(7).descriptorCount(1);
         }

         VkDescriptorPoolCreateInfo poolInfo = VkDescriptorPoolCreateInfo.calloc(stack).sType$Default().maxSets(sets).pPoolSizes(poolSizes);

         for (int s = 0; s < 4; s++) {
            VulkanAccess.check(VK12.vkCreateDescriptorPool(vkDevice, poolInfo, null, out), "vkCreateDescriptorPool(" + name + ")");
            this.descriptorPools[s] = out.get(0);
         }
      }
   }

   private static synchronized ComputePipeline.Compiled compiled(
      VulkanDevice device, String name, String glslSource, ComputePipeline.Binding[] bindings, int pushConstantBytes
   ) {
      ComputePipeline.Compiled known = COMPILED.get(glslSource);
      if (known == null || known.device != device) {
         known = compile(device, name, glslSource, bindings, pushConstantBytes);
         COMPILED.put(glslSource, known);
      }

      return known;
   }

   private static ComputePipeline.Compiled compile(VulkanDevice device, String name, String glslSource, ComputePipeline.Binding[] bindings, int pushConstantBytes) {
      VkDevice vkDevice = device.vkDevice();
      long compiler = Shaderc.shaderc_compiler_initialize();
      long options = Shaderc.shaderc_compile_options_initialize();
      if (compiler != 0L && options != 0L) {
         long compiled = 0L;

         try {
            try (MemoryStack stack = MemoryStack.stackPush()) {
               Shaderc.shaderc_compile_options_set_optimization_level(options, 2);
               Shaderc.shaderc_compile_options_set_target_env(options, 0, 4202496);
               compiled = Shaderc.shaderc_compile_into_spv(compiler, glslSource, 2, name, "main", options);
               if (Shaderc.shaderc_result_get_compilation_status(compiled) != 0) {
                  throw new IllegalStateException("Compute shader '" + name + "' failed to compile:\n" + Shaderc.shaderc_result_get_error_message(compiled));
               }

               ByteBuffer spv = Shaderc.shaderc_result_get_bytes(compiled);
               LongBuffer out = stack.callocLong(1);
               VulkanAccess.check(
                  VK12.vkCreateShaderModule(vkDevice, VkShaderModuleCreateInfo.calloc(stack).sType$Default().pCode(spv), null, out),
                  "vkCreateShaderModule(" + name + ")"
               );
               long shaderModule = out.get(0);
               Buffer vkBindings = VkDescriptorSetLayoutBinding.calloc(bindings.length, stack);

               for (int i = 0; i < bindings.length; i++) {
                  ((VkDescriptorSetLayoutBinding)vkBindings.get(i))
                     .binding(bindings[i].binding())
                     .descriptorType(bindings[i].descriptorType())
                     .descriptorCount(1)
                     .stageFlags(32);
               }

               VulkanAccess.check(
                  VK12.vkCreateDescriptorSetLayout(vkDevice, VkDescriptorSetLayoutCreateInfo.calloc(stack).sType$Default().pBindings(vkBindings), null, out),
                  "vkCreateDescriptorSetLayout(" + name + ")"
               );
               long descriptorSetLayout = out.get(0);
               VkPipelineLayoutCreateInfo layoutInfo = VkPipelineLayoutCreateInfo.calloc(stack)
                  .sType$Default()
                  .pSetLayouts(stack.longs(descriptorSetLayout));
               if (pushConstantBytes > 0) {
                  layoutInfo.pPushConstantRanges(VkPushConstantRange.calloc(1, stack).stageFlags(32).offset(0).size(pushConstantBytes));
               }

               VulkanAccess.check(VK12.vkCreatePipelineLayout(vkDevice, layoutInfo, null, out), "vkCreatePipelineLayout(" + name + ")");
               long pipelineLayout = out.get(0);
               org.lwjgl.vulkan.VkComputePipelineCreateInfo.Buffer pipeInfo = VkComputePipelineCreateInfo.calloc(1, stack)
                  .sType$Default()
                  .layout(pipelineLayout);
               ((VkComputePipelineCreateInfo)pipeInfo.get(0)).stage().sType$Default().stage(32).module(shaderModule).pName(stack.UTF8("main"));
               VulkanAccess.check(VK12.vkCreateComputePipelines(vkDevice, 0L, pipeInfo, null, out), "vkCreateComputePipelines(" + name + ")");
               long pipeline = out.get(0);
               return new ComputePipeline.Compiled(device, shaderModule, descriptorSetLayout, pipelineLayout, pipeline);
            }
         } finally {
            if (compiled != 0L) {
               Shaderc.shaderc_result_release(compiled);
            }

            Shaderc.shaderc_compile_options_release(options);
            Shaderc.shaderc_compiler_release(compiler);
         }
      } else {
         if (options != 0L) {
            Shaderc.shaderc_compile_options_release(options);
         }

         if (compiler != 0L) {
            Shaderc.shaderc_compiler_release(compiler);
         }

         throw new IllegalStateException("Failed to initialize Shaderc compiler");
      }
   }

   public void beginFrame(long frameIndex) {
      int slotToReset = this.ring.advance(frameIndex);
      if (slotToReset >= 0) {
         this.resetSlot(slotToReset);
      }
   }

   public void resetSlot(int slot) {
      VulkanAccess.check(VK12.vkResetDescriptorPool(this.device.vkDevice(), this.descriptorPools[slot], 0), "vkResetDescriptorPool");
   }

   public long allocateDescriptorSet(MemoryStack stack) {
      int slot = this.ring.currentSlot();
      if (slot < 0) {
         this.beginFrame(0L);
         slot = this.ring.currentSlot();
      }

      return this.allocateDescriptorSet(slot, stack);
   }

   public long allocateDescriptorSet(int slot, MemoryStack stack) {
      LongBuffer out = stack.callocLong(1);
      VkDescriptorSetAllocateInfo info = VkDescriptorSetAllocateInfo.calloc(stack)
         .sType$Default()
         .descriptorPool(this.descriptorPools[slot])
         .pSetLayouts(stack.longs(this.descriptorSetLayout));
      VulkanAccess.check(VK12.vkAllocateDescriptorSets(this.device.vkDevice(), info, out), "vkAllocateDescriptorSets");
      return out.get(0);
   }

   public static void writeStorageBuffer(VkWriteDescriptorSet write, MemoryStack stack, long set, int binding, long buffer, long offset, long range) {
      write.sType$Default()
         .dstSet(set)
         .dstBinding(binding)
         .descriptorCount(1)
         .descriptorType(7)
         .pBufferInfo(VkDescriptorBufferInfo.calloc(1, stack).buffer(buffer).offset(offset).range(range));
   }

   public static void writeCombinedImageSampler(VkWriteDescriptorSet write, MemoryStack stack, long set, int binding, long sampler, long imageView) {
      write.sType$Default()
         .dstSet(set)
         .dstBinding(binding)
         .descriptorCount(1)
         .descriptorType(1)
         .pImageInfo(VkDescriptorImageInfo.calloc(1, stack).sampler(sampler).imageView(imageView).imageLayout(1));
   }

   /** A buffer that the shader reads as numbers of one format. */
   public static void writeTexelBuffer(VkWriteDescriptorSet write, MemoryStack stack, long set, int binding, long bufferView) {
      write.sType$Default().dstSet(set).dstBinding(binding).descriptorCount(1).descriptorType(4).pTexelBufferView(stack.longs(bufferView));
   }

   public static void writeStorageImage(VkWriteDescriptorSet write, MemoryStack stack, long set, int binding, long imageView) {
      write.sType$Default()
         .dstSet(set)
         .dstBinding(binding)
         .descriptorCount(1)
         .descriptorType(3)
         .pImageInfo(VkDescriptorImageInfo.calloc(1, stack).sampler(0L).imageView(imageView).imageLayout(1));
   }

   public void updateDescriptorSets(org.lwjgl.vulkan.VkWriteDescriptorSet.Buffer writes) {
      VK12.vkUpdateDescriptorSets(this.device.vkDevice(), writes, null);
   }

   public void bind(VkCommandBuffer cmd, MemoryStack stack, long descriptorSet) {
      VK12.vkCmdBindPipeline(cmd, 1, this.pipeline);
      VK12.vkCmdBindDescriptorSets(cmd, 1, this.pipelineLayout, 0, stack.longs(descriptorSet), null);
   }

   public void pushConstants(VkCommandBuffer cmd, ByteBuffer data) {
      if (data.remaining() != this.pushConstantBytes) {
         throw new IllegalArgumentException("Push constant size mismatch: expected " + this.pushConstantBytes + ", got " + data.remaining());
      }

      VK12.vkCmdPushConstants(cmd, this.pipelineLayout, 32, 0, data);
   }

   public long pipelineLayout() {
      return this.pipelineLayout;
   }

   public static void dispatch1D(VkCommandBuffer cmd, int itemCount, int groupSize) {
      int groups = (itemCount + groupSize - 1) / groupSize;
      if (groups > 0) {
         VK12.vkCmdDispatch(cmd, groups, 1, 1);
      }
   }

   public static void dispatch2D(VkCommandBuffer cmd, int width, int height, int groupX, int groupY) {
      int gx = (width + groupX - 1) / groupX;
      int gy = (height + groupY - 1) / groupY;
      if (gx > 0 && gy > 0) {
         VK12.vkCmdDispatch(cmd, gx, gy, 1);
      }
   }

   @Override
   public void close() {
      if (!this.closed) {
         this.closed = true;
         VkDevice vkDevice = this.device.vkDevice();
         long[] pools = (long[])this.descriptorPools.clone();
         this.device.createCommandEncoder().queueForDestroy(() -> {
            for (long pool : pools) {
               if (pool != 0L) {
                  VK12.vkDestroyDescriptorPool(vkDevice, pool, null);
               }
            }
         });
      }
   }

   /** When the game ends. */
   public static synchronized void forgetAll() {
      for (ComputePipeline.Compiled compiled : COMPILED.values()) {
         VkDevice vkDevice = compiled.device.vkDevice();
         compiled.device.createCommandEncoder().queueForDestroy(() -> {
            VK12.vkDestroyPipeline(vkDevice, compiled.pipeline, null);
            VK12.vkDestroyPipelineLayout(vkDevice, compiled.pipelineLayout, null);
            VK12.vkDestroyDescriptorSetLayout(vkDevice, compiled.descriptorSetLayout, null);
            VK12.vkDestroyShaderModule(vkDevice, compiled.shaderModule, null);
         });
      }

      COMPILED.clear();
   }

   public record Binding(int binding, int descriptorType) {
   }

   private record Compiled(VulkanDevice device, long shaderModule, long descriptorSetLayout, long pipelineLayout, long pipeline) {
   }

   static final class FrameSlotRing {
      private final int slots;
      private int currentSlot = -1;
      private long currentFrame;
      private boolean initialized;

      FrameSlotRing(int slots) {
         this.slots = slots;
      }

      int advance(long frameIndex) {
         int slot = Math.floorMod(frameIndex, this.slots);
         if (this.initialized && frameIndex == this.currentFrame) {
            return -1;
         }

         this.initialized = true;
         this.currentFrame = frameIndex;
         this.currentSlot = slot;
         return slot;
      }

      int currentSlot() {
         return this.currentSlot;
      }
   }
}
