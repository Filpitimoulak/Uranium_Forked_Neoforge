package dev.uranium.client.mixin.core;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.uranium.client.vertex.DirectVertices;
import dev.uranium.client.vertex.LateModels;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BufferBuilder.class)
abstract class BufferBuilderMixin implements DirectVertices {
   @Shadow
   @Final
   private static int MAX_VERTEX_COUNT;
   @Shadow
   @Final
   private ByteBufferBuilder buffer;
   @Shadow
   private long vertexPointer;
   @Shadow
   private int vertices;
   @Shadow
   @Final
   private VertexFormat format;
   @Shadow
   @Final
   private PrimitiveTopology primitiveTopology;
   @Shadow
   @Final
   private int vertexSize;
   @Unique
   private @Nullable LateModels uranium$late;

   @Shadow
   private void ensureBuilding() {
   }

   @Shadow
   private void endLastVertex() {
   }

   @Override
   public boolean uranium$accepts(VertexFormat format) {
      return SUPPORTED && this.format == format && this.primitiveTopology != PrimitiveTopology.LINES && (Class<?>)this.getClass() == BufferBuilder.class;
   }

   @Override
   public @Nullable LateModels uranium$late() {
      return this.uranium$late;
   }

   @Override
   public void uranium$setLate(LateModels late) {
      this.uranium$late = late;
   }

   @Override
   public long uranium$reserve(int count) {
      this.ensureBuilding();
      this.endLastVertex();
      if (this.vertices + count > MAX_VERTEX_COUNT) {
         throw new IllegalStateException("Trying to write too many vertices (>" + MAX_VERTEX_COUNT + ") into BufferBuilder");
      }

      this.vertices += count;
      long pointer = this.buffer.reserve(count * this.vertexSize);
      this.vertexPointer = pointer + (long)(count - 1) * this.vertexSize;
      return pointer;
   }
}
