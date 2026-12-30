package dev.uranium.client.vulkan;

import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import java.nio.ByteBuffer;
import java.nio.LongBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.shaderc.Shaderc;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorPoolCreateInfo;
import org.lwjgl.vulkan.VkDescriptorPoolSize;
import org.lwjgl.vulkan.VkDescriptorSetAllocateInfo;
import org.lwjgl.vulkan.VkDescriptorSetLayoutBinding;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkGraphicsPipelineCreateInfo;
import org.lwjgl.vulkan.VkPipelineColorBlendAttachmentState;
import org.lwjgl.vulkan.VkPipelineColorBlendStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDepthStencilStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDynamicStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineInputAssemblyStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineLayoutCreateInfo;
import org.lwjgl.vulkan.VkPipelineMultisampleStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRasterizationStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineShaderStageCreateInfo;
import org.lwjgl.vulkan.VkPipelineVertexInputStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineViewportStateCreateInfo;
import org.lwjgl.vulkan.VkPushConstantRange;
import org.lwjgl.vulkan.VkShaderModuleCreateInfo;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

/**
 * Draws boxes that change no pixel: their shader only notes in a buffer that one of their pixels was in front of the depth that is there. The game's
 * own pipelines know no buffers that a shader writes to, so this one is made by hand. All sets have the storage buffers 0, 1 and 2.
 */
public final class BoxPipeline implements AutoCloseable {
   public static final int PUSHED = 96;
   private static final int STAGES = 17;
   private static final int BUFFERS = 3;
   private final VulkanDevice device;
   private final long setLayout;
   private final long pipelineLayout;
   private final long pipeline;

   public BoxPipeline(VulkanDevice device, RenderPassLayout.Subpass subpass, String vertex, String fragment) {
      this.device = device;
      VkDevice vk = device.vkDevice();

      try (MemoryStack stack = MemoryStack.stackPush()) {
         LongBuffer out = stack.callocLong(1);
         long vertexModule = module(vk, stack, vertex, 0, "uranium_boxes.vert");
         long fragmentModule = module(vk, stack, fragment, 1, "uranium_boxes.frag");
         VkDescriptorSetLayoutBinding.Buffer bindings = VkDescriptorSetLayoutBinding.calloc(BUFFERS, stack);

         for (int i = 0; i < BUFFERS; i++) {
            bindings.get(i).binding(i).descriptorType(7).descriptorCount(1).stageFlags(STAGES);
         }

         VulkanAccess.check(VK12.vkCreateDescriptorSetLayout(vk, VkDescriptorSetLayoutCreateInfo.calloc(stack).sType$Default().pBindings(bindings), null, out), "boxes: set layout");
         this.setLayout = out.get(0);
         VkPushConstantRange.Buffer pushed = VkPushConstantRange.calloc(1, stack).stageFlags(STAGES).offset(0).size(PUSHED);
         VulkanAccess.check(
            VK12.vkCreatePipelineLayout(vk, VkPipelineLayoutCreateInfo.calloc(stack).sType$Default().pSetLayouts(stack.longs(this.setLayout)).pPushConstantRanges(pushed), null, out),
            "boxes: pipeline layout"
         );
         this.pipelineLayout = out.get(0);
         ByteBuffer main = stack.UTF8("main");
         VkPipelineShaderStageCreateInfo.Buffer stages = VkPipelineShaderStageCreateInfo.calloc(2, stack);
         stages.get(0).sType$Default().stage(1).module(vertexModule).pName(main);
         stages.get(1).sType$Default().stage(16).module(fragmentModule).pName(main);
         // Everything zero: the boxes write no color. And no depth, below.
         VkPipelineColorBlendAttachmentState.Buffer colors = VkPipelineColorBlendAttachmentState.calloc(subpass.colorAttachments().size(), stack);
         VkGraphicsPipelineCreateInfo.Buffer info = VkGraphicsPipelineCreateInfo.calloc(1, stack)
            .sType$Default()
            .pStages(stages)
            .pVertexInputState(VkPipelineVertexInputStateCreateInfo.calloc(stack).sType$Default())
            .pInputAssemblyState(VkPipelineInputAssemblyStateCreateInfo.calloc(stack).sType$Default().topology(3))
            .pViewportState(VkPipelineViewportStateCreateInfo.calloc(stack).sType$Default().viewportCount(1).scissorCount(1))
            .pRasterizationState(VkPipelineRasterizationStateCreateInfo.calloc(stack).sType$Default().polygonMode(0).cullMode(0).frontFace(1).lineWidth(1.0F))
            .pMultisampleState(VkPipelineMultisampleStateCreateInfo.calloc(stack).sType$Default().rasterizationSamples(1))
            .pDepthStencilState(VkPipelineDepthStencilStateCreateInfo.calloc(stack).sType$Default().depthTestEnable(true).depthWriteEnable(false).depthCompareOp(6))
            .pColorBlendState(VkPipelineColorBlendStateCreateInfo.calloc(stack).sType$Default().pAttachments(colors))
            .pDynamicState(VkPipelineDynamicStateCreateInfo.calloc(stack).sType$Default().pDynamicStates(stack.ints(0, 1)))
            .layout(this.pipelineLayout)
            .renderPass(device.renderpassCache().getRenderPass(subpass.renderPassLayout()))
            .subpass(subpass.index());
         int result = VK12.vkCreateGraphicsPipelines(vk, 0L, info, null, out);
         VK12.vkDestroyShaderModule(vk, vertexModule, null);
         VK12.vkDestroyShaderModule(vk, fragmentModule, null);
         VulkanAccess.check(result, "boxes: pipeline");
         this.pipeline = out.get(0);
      }
   }

   private static long module(VkDevice vk, MemoryStack stack, String source, int kind, String name) {
      long compiler = Shaderc.shaderc_compiler_initialize();
      long options = Shaderc.shaderc_compile_options_initialize();
      long compiled = 0L;

      try {
         Shaderc.shaderc_compile_options_set_optimization_level(options, 2);
         Shaderc.shaderc_compile_options_set_target_env(options, 0, 4202496);
         compiled = Shaderc.shaderc_compile_into_spv(compiler, source, kind, name, "main", options);
         if (Shaderc.shaderc_result_get_compilation_status(compiled) != 0) {
            throw new IllegalStateException(name + " failed to compile:\n" + Shaderc.shaderc_result_get_error_message(compiled));
         }

         LongBuffer out = stack.callocLong(1);
         VulkanAccess.check(
            VK12.vkCreateShaderModule(vk, VkShaderModuleCreateInfo.calloc(stack).sType$Default().pCode(Shaderc.shaderc_result_get_bytes(compiled)), null, out), name
         );
         return out.get(0);
      } finally {
         if (compiled != 0L) {
            Shaderc.shaderc_result_release(compiled);
         }

         Shaderc.shaderc_compile_options_release(options);
         Shaderc.shaderc_compiler_release(compiler);
      }
   }

   /** With the pipeline and its set bound, one draw for all boxes: six corners for each of the three sides that look towards the eye. */
   public void draw(VkCommandBuffer cmd, Buffers buffers, ByteBuffer pushed, int boxes) {
      try (MemoryStack stack = MemoryStack.stackPush()) {
         VK12.vkCmdBindPipeline(cmd, 0, this.pipeline);
         VK12.vkCmdBindDescriptorSets(cmd, 0, this.pipelineLayout, 0, stack.longs(buffers.set), null);
         VK12.vkCmdPushConstants(cmd, this.pipelineLayout, STAGES, 0, pushed);
         VK12.vkCmdDraw(cmd, 18, boxes, 0, 0);
      }
   }

   public Buffers buffers() {
      return new Buffers(this.device, this.setLayout);
   }

   @Override
   public void close() {
      VkDevice vk = this.device.vkDevice();
      this.device.createCommandEncoder().queueForDestroy(() -> {
         VK12.vkDestroyPipeline(vk, this.pipeline, null);
         VK12.vkDestroyPipelineLayout(vk, this.pipelineLayout, null);
         VK12.vkDestroyDescriptorSetLayout(vk, this.setLayout, null);
      });
   }

   /** The set of one frame. Only to be changed while the card doesn't use it. */
   public static final class Buffers implements AutoCloseable {
      private final VulkanDevice device;
      private final long pool;
      private final long set;

      private Buffers(VulkanDevice device, long setLayout) {
         this.device = device;

         try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer out = stack.callocLong(1);
            VkDescriptorPoolSize.Buffer size = VkDescriptorPoolSize.calloc(1, stack).type(7).descriptorCount(BUFFERS);
            VulkanAccess.check(VK12.vkCreateDescriptorPool(device.vkDevice(), VkDescriptorPoolCreateInfo.calloc(stack).sType$Default().maxSets(1).pPoolSizes(size), null, out), "boxes: pool");
            this.pool = out.get(0);
            VulkanAccess.check(
               VK12.vkAllocateDescriptorSets(device.vkDevice(), VkDescriptorSetAllocateInfo.calloc(stack).sType$Default().descriptorPool(this.pool).pSetLayouts(stack.longs(setLayout)), out), "boxes: set"
            );
            this.set = out.get(0);
         }
      }

      public void set(long... buffers) {
         try (MemoryStack stack = MemoryStack.stackPush()) {
            VkWriteDescriptorSet.Buffer writes = VkWriteDescriptorSet.calloc(BUFFERS, stack);

            for (int i = 0; i < BUFFERS; i++) {
               writes.get(i)
                  .sType$Default()
                  .dstSet(this.set)
                  .dstBinding(i)
                  .descriptorCount(1)
                  .descriptorType(7)
                  .pBufferInfo(VkDescriptorBufferInfo.calloc(1, stack).buffer(buffers[i]).offset(0L).range(-1L));
            }

            VK12.vkUpdateDescriptorSets(this.device.vkDevice(), writes, null);
         }
      }

      @Override
      public void close() {
         VkDevice vk = this.device.vkDevice();
         this.device.createCommandEncoder().queueForDestroy(() -> VK12.vkDestroyDescriptorPool(vk, this.pool, null));
      }
   }
}
