package dev.uranium.client.mixin.terrain.buffer_views;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.backend.vulkan.Destroyable;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import dev.uranium.client.terrain.BufferViews;
import java.nio.LongBuffer;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkBufferViewCreateInfo;
import org.lwjgl.vulkan.VkDevice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VulkanRenderPass.class)
abstract class VulkanRenderPassMixin {
   @WrapOperation(
      method = "pushDescriptors",
      at = @At(
         value = "INVOKE",
         target = "Lorg/lwjgl/vulkan/VK12;vkCreateBufferView(Lorg/lwjgl/vulkan/VkDevice;Lorg/lwjgl/vulkan/VkBufferViewCreateInfo;Lorg/lwjgl/vulkan/VkAllocationCallbacks;Ljava/nio/LongBuffer;)I"
      )
   )
   private int uranium$takeOldView(
      VkDevice device,
      VkBufferViewCreateInfo info,
      VkAllocationCallbacks allocator,
      LongBuffer result,
      Operation<Integer> original,
      @Local GpuBufferSlice slice,
      @Share("kept") LocalBooleanRef kept
   ) {
      kept.set(false);
      if (slice.buffer() instanceof BufferViews views) {
         long old = views.uranium$view(info.offset(), info.range(), info.format());
         if (old != 0L) {
            result.put(0, old);
            kept.set(true);
            return 0;
         } else {
            int answer = (Integer)original.call(new Object[]{device, info, allocator, result});
            kept.set(answer == 0 && views.uranium$keepView(info.offset(), info.range(), info.format(), result.get(0)));
            return answer;
         }
      } else {
         return (Integer)original.call(new Object[]{device, info, allocator, result});
      }
   }

   @WrapOperation(
      method = "pushDescriptors",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanCommandEncoder;queueForDestroy(Lcom/mojang/renderpearl/backend/vulkan/Destroyable;)V"
      )
   )
   private void uranium$keepView(VulkanCommandEncoder encoder, Destroyable view, Operation<Void> original, @Share("kept") LocalBooleanRef kept) {
      if (!kept.get()) {
         original.call(new Object[]{encoder, view});
      }
   }
}
