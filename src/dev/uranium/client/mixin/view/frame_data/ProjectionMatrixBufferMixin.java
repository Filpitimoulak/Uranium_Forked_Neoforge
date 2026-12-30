package dev.uranium.client.mixin.view.frame_data;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.uranium.client.vulkan.FrameUniform;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the way in with a bare matrix, that is the world's camera. The other one uploads only what has changed. */
@Mixin(ProjectionMatrixBuffer.class)
abstract class ProjectionMatrixBufferMixin {
   @Unique
   private final FrameUniform uranium$inPlace = new FrameUniform("Camera projection matrix UBO, written in place");

   @WrapMethod(method = "getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;")
   private GpuBufferSlice uranium$write(Matrix4f matrix, Operation<GpuBufferSlice> original) {
      GpuBuffer written;

      try (MemoryStack stack = MemoryStack.stackPush()) {
         written = this.uranium$inPlace.write(Std140Builder.onStack(stack, RenderSystem.PROJECTION_MATRIX_UBO_SIZE).putMat4f(matrix).get());
      }

      return written != null ? written.slice(0L, RenderSystem.PROJECTION_MATRIX_UBO_SIZE) : original.call(matrix);
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void uranium$close(CallbackInfo ci) {
      this.uranium$inPlace.close();
   }
}
