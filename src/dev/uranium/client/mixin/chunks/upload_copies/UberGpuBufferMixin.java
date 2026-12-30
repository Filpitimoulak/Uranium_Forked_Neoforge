package dev.uranium.client.mixin.chunks.upload_copies;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.StagingBuffer;
import com.mojang.blaze3d.vertex.UberGpuBuffer;
import dev.uranium.client.chunk.StagingPlaces;
import java.nio.ByteBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(UberGpuBuffer.class)
abstract class UberGpuBufferMixin {
   @WrapOperation(
      method = "addAllocation",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/vertex/StagingBuffer;tryAppend(Ljava/nio/ByteBuffer;)Lcom/mojang/blaze3d/vertex/StagingBuffer$BufferHandle;"
      )
   )
   private StagingBuffer.BufferHandle uranium$alreadyThere(StagingBuffer staging, ByteBuffer mesh, Operation<StagingBuffer.BufferHandle> original) {
      StagingBuffer.BufferHandle copied = StagingPlaces.Copied.take(mesh);
      return copied != null ? copied : original.call(staging, mesh);
   }
}
