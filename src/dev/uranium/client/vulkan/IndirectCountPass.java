package dev.uranium.client.vulkan;

import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.List;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;
import org.lwjgl.vulkan.VkCommandBuffer;

public interface IndirectCountPass {
   void uranium$drawIndexedIndirectCount(long var1, long var3, long var5, long var7, int var9);

   /** One indirect draw with an index buffer of 32 bit numbers that isn't one of the game's. Whoever draws next has to set his own again. */
   default void uranium$drawIndexedIndirect(long indexBuffer, long commandBuffer, long commandOffset) {
      throw new UnsupportedOperationException("drawIndexedIndirect with a foreign index buffer requires the Vulkan backend");
   }

   default void uranium$suspendForCompute(Consumer<VkCommandBuffer> computeWork) {
      throw new UnsupportedOperationException("suspendForCompute requires the Vulkan backend");
   }

   default void uranium$suspendForCompute(RenderPassLayout layout, List<GpuTextureView> attachments, Consumer<VkCommandBuffer> computeWork) {
      throw new UnsupportedOperationException("suspendForCompute requires the Vulkan backend");
   }

   /** For commands of our own in the middle of a pass. Whoever draws next has to set its pipeline again. */
   default VkCommandBuffer uranium$commands() {
      throw new UnsupportedOperationException("requires the Vulkan backend");
   }

   default @Nullable GpuTextureView uranium$depthAttachment() {
      return null;
   }
}
