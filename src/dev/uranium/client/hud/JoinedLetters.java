package dev.uranium.client.hud;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.uranium.client.vertex.DirectVertices;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

/** Letters that are drawn one after the other from the same picture. Their corners are written by the letters themselves, once, and copied from then on. */
final class JoinedLetters implements TextRenderable {
   private static @Nullable ByteBufferBuilder scratch;
   private final List<TextRenderable> letters = new ArrayList<>();
   private final GpuTextureView texture;
   private final GuiPipeline pipeline;
   private int @Nullable [] corners;
   private int count;
   private @Nullable VertexFormat format;
   private final Matrix4f pose = new Matrix4f();
   private int light;
   private boolean flat;

   JoinedLetters(TextRenderable first) {
      this.texture = first.textureView();
      this.pipeline = first.guiPipeline();
      this.letters.add(first);
   }

   boolean add(TextRenderable next) {
      return next.textureView() == this.texture && next.guiPipeline() == this.pipeline && this.letters.add(next);
   }

   @Override
   public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) {
      VertexFormat format = this.pipeline.pipeline().getVertexFormatBinding(0);
      if (format != null && buffer instanceof DirectVertices target && target.uranium$accepts(format)
         && this.pipeline.pipeline().getPrimitiveTopology() == PrimitiveTopology.QUADS) {
         if (this.corners == null || this.format != format || this.light != light || this.flat != flat || !this.pose.equals(pose)) {
            this.write(pose, format, light, flat);
         }

         if (this.count > 0) {
            MemoryUtil.memIntBuffer(target.uranium$reserve(this.count), this.corners.length).put(this.corners);
         }
      } else {
         this.letters.forEach(letter -> letter.render(pose, buffer, light, flat));
      }
   }

   private void write(Matrix4fc pose, VertexFormat format, int light, boolean flat) {
      if (scratch == null) {
         scratch = new ByteBufferBuilder(16384);
      }

      BufferBuilder builder = new BufferBuilder(scratch, PrimitiveTopology.QUADS, format);
      this.letters.forEach(letter -> letter.render(pose, builder, light, flat));

      try (MeshData mesh = builder.build()) {
         if (mesh == null) {
            this.corners = new int[0];
            this.count = 0;
         } else {
            IntBuffer written = mesh.vertexBuffer().order(ByteOrder.nativeOrder()).asIntBuffer();
            this.corners = new int[written.remaining()];
            written.get(this.corners);
            this.count = mesh.drawState().vertexCount();
         }
      }

      this.format = format;
      this.light = light;
      this.flat = flat;
      this.pose.set(pose);
   }

   @Override
   public RenderType renderType(Font.DisplayMode mode) {
      return this.letters.getFirst().renderType(mode);
   }

   @Override
   public GpuTextureView textureView() {
      return this.texture;
   }

   @Override
   public GuiPipeline guiPipeline() {
      return this.pipeline;
   }

   @Override
   public float left() {
      return (float)this.letters.stream().mapToDouble(TextRenderable::left).min().orElse(0.0);
   }

   @Override
   public float top() {
      return (float)this.letters.stream().mapToDouble(TextRenderable::top).min().orElse(0.0);
   }

   @Override
   public float right() {
      return (float)this.letters.stream().mapToDouble(TextRenderable::right).max().orElse(0.0);
   }

   @Override
   public float bottom() {
      return (float)this.letters.stream().mapToDouble(TextRenderable::bottom).max().orElse(0.0);
   }
}
