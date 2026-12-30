package dev.uranium.client.mixin.terrain.draw_lists;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.uranium.client.compat.Axiom;
import dev.uranium.client.terrain.NarrowSight;
import dev.uranium.client.terrain.SeenBoxes;
import dev.uranium.client.terrain.TerrainDrawLists;
import dev.uranium.compat.StandsInFor;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.DynamicGpuData.ChunkSectionInfo;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender.GpuMultiDrawIndexedIndirect;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.util.Util;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@StandsInFor(
   value = {
         "net.minecraft.client.renderer.LevelRenderer.extractSectionDrawGroups",
         "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection.getVisibility",
         "net.minecraft.client.renderer.DynamicGpuData.writeChunkSectionCommands",
         "net.minecraft.client.renderer.DynamicGpuData.writeChunkSectionsInstanced"
   },
   middleOf = "net.minecraft.client.renderer.LevelRenderer.prepareChunkRendersIndirect"
)
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
   @Shadow
   @Final
   private ObjectArrayList<RenderSection> visibleSections;
   @Shadow
   @Final
   private LevelRenderState levelRenderState;
   @Shadow
   @Final
   private OptionsRenderState optionsRenderState;
   @Shadow
   private @Nullable SectionRenderDispatcher sectionRenderDispatcher;
   @Unique
   private final TerrainDrawLists uranium$drawLists = new TerrainDrawLists();
   @Unique
   private final @Nullable SeenBoxes uranium$boxes = SeenBoxes.ON ? new SeenBoxes() : null;
   @Unique
   private final NarrowSight uranium$sight = new NarrowSight();
   @Shadow
   private @Nullable ViewArea viewArea;

   @Inject(method = "resetLevelRenderData", at = @At("HEAD"))
   private void uranium$forget(CallbackInfo ci) {
      this.uranium$drawLists.forget();
      this.uranium$sight.forget();
      if (this.uranium$boxes != null) {
         this.uranium$boxes.forget();
      }
   }

   @WrapOperation(
      method = "prepareChunkRendersIndirect",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;extractSectionDrawGroups(ZLjava/util/List;Ljava/util/Map;)I")
   )
   private int uranium$buildLists(
      LevelRenderer renderer,
      boolean keepTranslucentOrder,
      List<ChunkSectionInfo> sections,
      Map<ChunkSectionLayer, List<?>> groups,
      Operation<Integer> original,
      @Local(argsOnly = true) Matrix4fc modelView,
      @Share("lists") LocalRef<TerrainDrawLists.Result> lists
   ) {
      SectionRenderDispatcher dispatcher = this.sectionRenderDispatcher;
      if (dispatcher != null && !Axiom.hidesOne(this.visibleSections.elements(), this.visibleSections.size())) {
         Object[] drawn = this.visibleSections.elements();
         int count = this.visibleSections.size();
         if (NarrowSight.ON && this.uranium$sight.pick(this.viewArea, drawn, count, this.levelRenderState.cameraRenderState)) {
            drawn = this.uranium$sight.drawn();
            count = this.uranium$sight.count();
         }

         TerrainDrawLists.Result result = this.uranium$drawLists
            .build(
               dispatcher,
               drawn,
               count,
               this.levelRenderState.cameraRenderState.pos,
               Util.getMillis(),
               Util.toMillis(this.optionsRenderState.chunkSectionFadeInTime),
               keepTranslucentOrder,
               RenderSystem.getDynamicUniforms(),
               this.uranium$boxes,
               modelView
            );
         lists.set(result);
         return result.largestSharedIndexCount();
      } else {
         return (Integer)original.call(new Object[]{renderer, keepTranslucentOrder, sections, groups});
      }
   }

   @ModifyArg(
      method = "prepareChunkRendersIndirect",
      index = 1,
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$DrawIndirect;<init>(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Ljava/util/EnumMap;ILcom/mojang/renderpearl/api/buffers/GpuBufferSlice;)V"
      )
   )
   private EnumMap<ChunkSectionLayer, List<GpuMultiDrawIndexedIndirect>> uranium$useDraws(
      EnumMap<ChunkSectionLayer, List<GpuMultiDrawIndexedIndirect>> empty, @Share("lists") LocalRef<TerrainDrawLists.Result> lists
   ) {
      return lists.get() != null ? ((TerrainDrawLists.Result)lists.get()).draws() : empty;
   }

   @ModifyArg(
      method = "prepareChunkRendersIndirect",
      index = 3,
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$DrawIndirect;<init>(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Ljava/util/EnumMap;ILcom/mojang/renderpearl/api/buffers/GpuBufferSlice;)V"
      )
   )
   private GpuBufferSlice uranium$useSections(GpuBufferSlice empty, @Share("lists") LocalRef<TerrainDrawLists.Result> lists) {
      return lists.get() != null ? ((TerrainDrawLists.Result)lists.get()).sections() : empty;
   }
}
