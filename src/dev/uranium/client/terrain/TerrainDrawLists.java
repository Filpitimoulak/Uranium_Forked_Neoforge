package dev.uranium.client.terrain;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender.GpuMultiDrawIndexedIndirect;
import net.minecraft.client.renderer.chunk.SectionMesh.SectionDraw;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSectionBufferSlice;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

public final class TerrainDrawLists {
   private static final ChunkSectionLayer[] LAYERS = ChunkSectionLayer.values();
   private static final DrawCollector.Numbering NUMBERING = new DrawCollector.Numbering();
   private final DrawCollector collector = new DrawCollector(DynamicGpuData.CHUNK_SECTION_UBO_SIZE, NUMBERING);

   public TerrainDrawLists.Result build(
      SectionRenderDispatcher dispatcher,
      Object[] visibleSections,
      int visibleCount,
      Vec3 camera,
      long now,
      long fadeDuration,
      boolean keepTranslucentOrder,
      DynamicGpuData gpuData
   ) {
      return this.build(dispatcher, visibleSections, visibleCount, camera, now, fadeDuration, keepTranslucentOrder, gpuData, null, null);
   }

   /** With boxes, what probably can't be seen is only drawn once its box was, see SeenBoxes. */
   public TerrainDrawLists.Result build(
      SectionRenderDispatcher dispatcher,
      Object[] visibleSections,
      int visibleCount,
      Vec3 camera,
      long now,
      long fadeDuration,
      boolean keepTranslucentOrder,
      DynamicGpuData gpuData,
      @Nullable SeenBoxes boxes,
      @Nullable Matrix4fc modelView
   ) {
      DrawCollector collector = this.collector;
      boolean changed = collector.update(visibleSections, visibleCount, camera, now, fadeDuration, keepTranslucentOrder, mesh -> resolve(dispatcher, mesh));
      EnumMap<ChunkSectionLayer, List<GpuMultiDrawIndexedIndirect>> draws = boxes != null
            && collector.commandCount() > 0
            && boxes.choose(collector, changed, visibleSections, visibleCount, camera, modelView)
         ? boxes.split(collector)
         : this.uploadCommands(gpuData);
      GpuBufferSlice sectionSlice = gpuData.writeChunkSectionsInstanced(List.of());
      if (collector.sectionCount() > 0) {
         sectionSlice = ((DynamicGpuDataStorages)gpuData).uranium$sectionStorage().uranium$write(collector.sections(), collector.sectionCount());
      }

      return new TerrainDrawLists.Result(draws, collector.largestSharedIndexCount(), sectionSlice);
   }

   public void forget() {
      this.collector.forget();
   }

   private EnumMap<ChunkSectionLayer, List<GpuMultiDrawIndexedIndirect>> uploadCommands(DynamicGpuData gpuData) {
      EnumMap<ChunkSectionLayer, List<GpuMultiDrawIndexedIndirect>> result = new EnumMap<>(ChunkSectionLayer.class);

      for (ChunkSectionLayer layer : LAYERS) {
         result.put(layer, new ArrayList<>());
      }

      if (this.collector.commandCount() > 0) {
         gpuData.writeChunkSectionCommands(List.of());
         GpuBufferSlice all = ((DynamicGpuDataStorages)gpuData)
            .uranium$commandStorage()
            .uranium$write(this.collector.commands(), this.collector.commandCount());
         long[] offset = new long[]{all.offset()};
         this.collector
            .forEachCall(
               (layerx, vertices, indices, indexType, commands) -> {
                  long length = commands * 20L;
                  result.get(layerx)
                     .add(
                        new GpuMultiDrawIndexedIndirect(
                           vertices.slice(), indices == null ? null : indices.slice(), indexType, all.buffer().slice(offset[0], length), commands
                        )
                     );
                  offset[0] += length;
               }
            );
      }

      return result;
   }

   private static List<SectionLayerDraw> resolve(SectionRenderDispatcher dispatcher, SectionMesh mesh) {
      dispatcher.lock();

      try {
         List<SectionLayerDraw> draws = new ArrayList<>(LAYERS.length);
         int texelSize = BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT.blockSize();

         for (ChunkSectionLayer layer : LAYERS) {
            SectionDraw draw = mesh.getSectionDraw(layer);
            RenderSectionBufferSlice slice = dispatcher.getRenderSectionSlice(mesh, layer);
            if (slice != null && draw != null && (!draw.hasCustomIndexBuffer() || slice.indexBuffer() != null)) {
               long faces = Long.divideUnsigned(draw.indexCount(), 6L);
               long bakedFaceOffset = slice.vertexBufferOffset() + faces * layer.vertexBufferFaceSize();
               boolean ownIndices = draw.hasCustomIndexBuffer();
               GpuBuffer indexBuffer = ownIndices ? slice.indexBuffer() : null;
               draws.add(
                  new SectionLayerDraw(
                     layer,
                     slice.vertexBuffer(),
                     indexBuffer,
                     ownIndices ? draw.indexType() : null,
                     draw.indexCount(),
                     ownIndices ? (int)(slice.indexBufferOffset() / draw.indexType().bytes) : 0,
                     (int)Long.divideUnsigned(slice.vertexBufferOffset(), texelSize),
                     (int)Long.divideUnsigned(bakedFaceOffset, texelSize),
                     !ownIndices && mesh instanceof FaceGroups.OfSection sorted ? sorted.uranium$groups(layer) : null
                  )
               );
            }
         }

         return draws;
      } finally {
         dispatcher.unlock();
      }
   }

   public record Result(EnumMap<ChunkSectionLayer, List<GpuMultiDrawIndexedIndirect>> draws, int largestSharedIndexCount, GpuBufferSlice sections) {
   }
}
