package dev.uranium.client.mixin.core;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.frontend.FrontendRenderPass;
import dev.uranium.client.timer.PassTimers;
import dev.uranium.client.vulkan.IndirectCountPass;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(FrontendRenderPass.class)
abstract class FrontendRenderPassIndirectMixin implements IndirectCountPass {
   @Override
   public void uranium$drawIndexedIndirectCount(long commandBuffer, long commandOffset, long countBuffer, long countOffset, int maxDrawCount) {
      FrontendRenderPass self = (FrontendRenderPass)(Object)this;
      if (self.backend instanceof IndirectCountPass vulkanPass) {
         if (PassTimers.ON) {
            PassTimers.draw(self::writeTimestamp, 1L, maxDrawCount, 0L);
         }

         vulkanPass.uranium$drawIndexedIndirectCount(commandBuffer, commandOffset, countBuffer, countOffset, maxDrawCount);
      } else {
         throw new UnsupportedOperationException("drawIndexedIndirectCount requires the Vulkan backend");
      }
   }

   @Override
   public void uranium$drawIndexedIndirect(long indexBuffer, long commandBuffer, long commandOffset) {
      FrontendRenderPass self = (FrontendRenderPass)(Object)this;
      if (self.backend instanceof IndirectCountPass vulkanPass) {
         if (PassTimers.ON) {
            PassTimers.draw(self::writeTimestamp, 1L, 1L, 0L);
         }

         vulkanPass.uranium$drawIndexedIndirect(indexBuffer, commandBuffer, commandOffset);
      } else {
         throw new UnsupportedOperationException("drawIndexedIndirect with a foreign index buffer requires the Vulkan backend");
      }
   }

   @Override
   public void uranium$suspendForCompute(Consumer<VkCommandBuffer> computeWork) {
      FrontendRenderPass self = (FrontendRenderPass)(Object)this;
      if (self.backend instanceof IndirectCountPass vulkanPass) {
         if (PassTimers.ON) {
            PassTimers.computeInPass(self::writeTimestamp);
         }

         vulkanPass.uranium$suspendForCompute(self.layout, self.attachmentTextureViews, computeWork);
      } else {
         throw new UnsupportedOperationException("suspendForCompute requires the Vulkan backend");
      }
   }

   @Override
   public VkCommandBuffer uranium$commands() {
      return ((IndirectCountPass)((FrontendRenderPass)(Object)this).backend).uranium$commands();
   }

   @Override
   public @Nullable GpuTextureView uranium$depthAttachment() {
      FrontendRenderPass self = (FrontendRenderPass)(Object)this;

      for (GpuTextureView view : self.attachmentTextureViews) {
         if (view.texture().getFormat().hasDepthAspect()) {
            return view;
         }
      }

      return null;
   }
}
