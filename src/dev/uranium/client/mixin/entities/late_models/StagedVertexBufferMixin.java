package dev.uranium.client.mixin.entities.late_models;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import dev.uranium.client.vertex.DirectVertices;
import dev.uranium.client.vertex.LateModels;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.StagedVertexBuffer.Draw;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StagedVertexBuffer.class)
abstract class StagedVertexBufferMixin implements LateModels.Holder {
   @Shadow
   @Final
   private ByteBufferBuilder stagingBuffer;
   @Unique
   private @Nullable LateModels uranium$late;

   @ModifyExpressionValue(method = "getVertexBuilder", at = @At(value = "NEW", target = "com/mojang/blaze3d/vertex/BufferBuilder"))
   private BufferBuilder uranium$writeModelsLate(BufferBuilder builder, Draw draw) {
      if (draw.quadSorting == null) {
         if (this.uranium$late == null) {
            this.uranium$late = new LateModels(this.stagingBuffer);
         }

         ((DirectVertices)builder).uranium$setLate(this.uranium$late);
      }

      return builder;
   }

   @WrapOperation(method = "uploadDrawsToBuffers", at = @At(value = "INVOKE", target = "Ljava/nio/ByteBuffer;put(Ljava/nio/ByteBuffer;)Ljava/nio/ByteBuffer;"))
   private ByteBuffer uranium$copyTheRest(ByteBuffer target, ByteBuffer source, Operation<ByteBuffer> original) {
      if (this.uranium$late != null && !this.uranium$late.isEmpty()) {
         this.uranium$late.copy(source, target);
         return target;
      } else {
         return (ByteBuffer)original.call(new Object[]{target, source});
      }
   }

   @Inject(
      method = "uploadDrawsToBuffers",
      at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice$MappedView;close()V", ordinal = 0)
   )
   private void uranium$writeModels(CallbackInfo ci) {
      if (this.uranium$late != null) {
         this.uranium$late.write();
      }
   }

   @Inject(method = "endDraw", at = @At("HEAD"))
   private void uranium$startAnew(CallbackInfo ci) {
      if (this.uranium$late != null) {
         this.uranium$late.clear();
      }
   }

   @Override
   public @Nullable LateModels uranium$lateModels() {
      return this.uranium$late;
   }
}
