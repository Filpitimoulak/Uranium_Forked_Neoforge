package dev.uranium.client.mixin.entities.out_of_sight;

import dev.uranium.client.entity.OutOfSight;
import java.util.concurrent.Future;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(SectionOcclusionGraph.class)
abstract class SectionOcclusionGraphMixin implements OutOfSight.Search {
   @Shadow
   private boolean needsFullUpdate;
   @Shadow
   private @Nullable Future<?> fullUpdateTask;
   @Shadow
   private double prevCamX;
   @Shadow
   private double prevCamY;
   @Shadow
   private double prevCamZ;

   @Override
   public boolean uranium$isBehind(double cameraX, double cameraY, double cameraZ) {
      return this.needsFullUpdate
         || this.fullUpdateTask != null && !this.fullUpdateTask.isDone()
         || Math.floor(cameraX / 8.0) != this.prevCamX
         || Math.floor(cameraY / 8.0) != this.prevCamY
         || Math.floor(cameraZ / 8.0) != this.prevCamZ;
   }
}
