package dev.uranium.client.mixin.view.small_uploads;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.device.GpuDevice;
import dev.uranium.client.vertex.LateModels;
import java.util.List;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The hand, the crosshair and the hotbar are a few hundred corners. The game copies them into the card's memory first, and the card finishes everything
 * else before that copy and waits again behind it. So few corners it can read where the game wrote them, then there is nothing to wait for.
 */
@Mixin(StagedVertexBuffer.class)
abstract class StagedVertexBufferMixin {
   /** From 64 boxes on, 55296 bytes, entities.card_corners may write corners into the card's own buffer. It needs the copy, so it goes first. */
   @Unique
   private static final int URANIUM$SMALL = 65536;
   @Unique
   private static final int URANIUM$READ_BY_DRAWS = GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_INDEX;
   @Shadow
   private @Nullable GpuBuffer currentVertexBuffer;
   @Shadow
   private @Nullable GpuBuffer currentIndexBuffer;

   @ModifyArg(
      method = "<init>",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/StagedVertexBuffer$GpuBufferPool;<init>(Ljava/util/function/Supplier;I)V", ordinal = 0),
      index = 1
   )
   private int uranium$drawsMayRead(int usage) {
      return usage | URANIUM$READ_BY_DRAWS;
   }

   @WrapOperation(
      method = "uploadDrawsToBuffers",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;copyToBuffer(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;)V"
      )
   )
   private void uranium$readInPlace(
      CommandEncoder encoder,
      GpuBufferSlice written,
      GpuBufferSlice target,
      Operation<Void> original,
      GpuDevice device,
      List<StagedVertexBuffer.Draw> draws,
      GpuBuffer vertices,
      @Nullable GpuBuffer indices,
      int vertexBytes,
      int indexBytes
   ) {
      if (this instanceof LateModels.Holder holder && holder.uranium$lateModels() != null && holder.uranium$lateModels().waitsForCopy()
         || vertexBytes + indexBytes > URANIUM$SMALL || vertexBytes % 4 != 0 || (written.buffer().usage() & URANIUM$READ_BY_DRAWS) != URANIUM$READ_BY_DRAWS) {
         original.call(encoder, written, target);
      } else if (target.buffer() == vertices) {
         this.currentVertexBuffer = written.buffer();
      } else {
         this.currentIndexBuffer = written.buffer();

         // They lie behind the corners there.
         for (StagedVertexBuffer.Draw draw : draws) {
            if (!draw.isEmpty() && draw.quadSorting != null) {
               draw.indexOffset += vertexBytes;
            }
         }
      }
   }
}
