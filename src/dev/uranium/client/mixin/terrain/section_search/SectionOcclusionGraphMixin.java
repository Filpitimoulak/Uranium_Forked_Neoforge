package dev.uranium.client.mixin.terrain.section_search;

import dev.uranium.client.terrain.SectionSearch;
import dev.uranium.compat.StandsInFor;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Queue;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.SectionOcclusionGraph.GraphStorage;
import net.minecraft.client.renderer.SectionOcclusionGraph.Node;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@StandsInFor(
   {
         "net.minecraft.client.renderer.SectionOcclusionGraph.getRelativeFrom",
         "net.minecraft.client.renderer.ViewArea.getRenderSectionAt",
         "net.minecraft.client.renderer.chunk.CompiledSectionMesh.facesCanSeeEachother"
   }
)
@Mixin(SectionOcclusionGraph.class)
abstract class SectionOcclusionGraphMixin {
   @Shadow
   private @Nullable ViewArea viewArea;
   @Unique
   private @Nullable ViewArea uranium$listed;
   @Unique
   private RenderSection @Nullable [] uranium$sections;

   @Inject(method = "runUpdates", at = @At("HEAD"), cancellable = true)
   private void uranium$searchDirectly(
      GraphStorage storage,
      Vec3 camera,
      Queue<Node> queue,
      boolean smart,
      Consumer<RenderSection> onAdded,
      LongOpenHashSet emptySections,
      LongOpenHashSet loadedChunks,
      CallbackInfo ci
   ) {
      ViewArea area = this.viewArea;
      if (area != null) {
         SectionSearch.run(area, this.uranium$sections(area), storage, camera, queue, smart, onAdded, emptySections, loadedChunks);
         ci.cancel();
      }
   }

   @Inject(method = "waitAndReset", at = @At("RETURN"))
   private void uranium$forgetWorld(@Nullable ViewArea area, CallbackInfo ci) {
      if (area == null) {
         this.uranium$listed = null;
         this.uranium$sections = null;
      }
   }

   @Unique
   private synchronized RenderSection[] uranium$sections(ViewArea area) {
      RenderSection[] sections = this.uranium$sections;
      if (sections == null || this.uranium$listed != area) {
         sections = SectionSearch.sections(area);
         this.uranium$sections = sections;
         this.uranium$listed = area;
      }

      return sections;
   }
}
