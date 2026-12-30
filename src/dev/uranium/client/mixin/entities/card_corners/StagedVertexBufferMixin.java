package dev.uranium.client.mixin.entities.card_corners;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.device.GpuDevice;
import dev.uranium.client.vertex.CardCorners;
import dev.uranium.client.vertex.LateModels;
import java.nio.ByteBuffer;
import java.util.List;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Without entities.late_models there is no list of boxes, then this does nothing. */
@Mixin(StagedVertexBuffer.class)
abstract class StagedVertexBufferMixin {
   @ModifyExpressionValue(
      method = "uploadDrawsToBuffers",
      at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice$MappedView;data()Ljava/nio/ByteBuffer;")
   )
   private ByteBuffer uranium$askCard(ByteBuffer data, GpuDevice device, List<StagedVertexBuffer.Draw> draws, GpuBuffer vertices, GpuBuffer indices, int size) {
      if (this instanceof LateModels.Holder holder && holder.uranium$lateModels() != null) {
         holder.uranium$lateModels().mayUseCard(MemoryUtil.memAddress(data), size);
      }

      return data;
   }

   @WrapOperation(
      method = "uploadDrawsToBuffers",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;copyToBuffer(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;)V",
         ordinal = 0
      )
   )
   private void uranium$copyTheRest(CommandEncoder encoder, GpuBufferSlice source, GpuBufferSlice target, Operation<Void> original) {
      CardCorners.Batch batch = this instanceof LateModels.Holder holder && holder.uranium$lateModels() != null ? holder.uranium$lateModels().takeBatch() : null;
      if (batch == null) {
         original.call(encoder, source, target);
      } else {
         batch.send(source, target);
      }
   }
}
