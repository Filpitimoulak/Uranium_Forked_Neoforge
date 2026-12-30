package dev.uranium.client.chunk;

import dev.uranium.client.mixin.chunks.task_queue.SectionTaskAccessor;
import net.minecraft.client.renderer.chunk.SectionTaskDynamicQueue;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection.SectionTask;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class SectionTaskQueue extends SectionTaskDynamicQueue {
   private final NearestTaskQueue<SectionTask> tasks = new NearestTaskQueue<SectionTask>() {
      protected boolean isCancelled(SectionTask task) {
         return ((SectionTaskAccessor)task).uranium$isCancelled();
      }

      protected boolean isRebuild(SectionTask task) {
         return task.isRecompile();
      }

      protected double distanceSqr(SectionTask task, double x, double y, double z) {
         BlockPos origin = task.getRenderOrigin();
         return origin.distToCenterSqr(x, y, z);
      }

      protected void cancel(SectionTask task) {
         task.cancel();
      }
   };

   @Override
   public void add(SectionTask task) {
      this.tasks.add(task);
   }

   @Override
   public SectionTask/* @Nullable */ poll(Vec3 cameraPos) {
      return this.tasks.poll(cameraPos.x, cameraPos.y, cameraPos.z);
   }

   @Override
   public int size() {
      return this.tasks.size();
   }

   @Override
   public void clear() {
      this.tasks.clear();
   }
}
