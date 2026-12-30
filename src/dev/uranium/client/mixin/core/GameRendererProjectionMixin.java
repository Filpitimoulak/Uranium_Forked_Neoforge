package dev.uranium.client.mixin.core;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.uranium.client.view.SmoothEdges;
import dev.uranium.client.vulkan.VulkanAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GameRenderer.class, priority = 1500)
abstract class GameRendererProjectionMixin {
   @Shadow
   @Final
   private RenderTarget mainRenderTarget;

   @WrapOperation(
      method = "renderLevel",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"
      ),
      require = 0
   )
   private GpuBufferSlice uranium$captureLevelProjection(ProjectionMatrixBuffer buffer, Matrix4f projection, Operation<GpuBufferSlice> original) {
      SmoothEdges.shift(projection, this.mainRenderTarget);
      VulkanAccess.recordLevelProjection(projection);
      return (GpuBufferSlice)original.call(new Object[]{buffer, projection});
   }
}
