package dev.uranium.client.mixin.chunks.upload_copies;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.uranium.client.chunk.StagingPlaces;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(RenderSection.class)
abstract class RenderSectionMixin {
   @Shadow
   @Final
   SectionRenderDispatcher this$0;

   /** The render thread is the one that would be waited for, so it goes on as before. */
   @WrapMethod(method = "addSectionBuffersToUberBuffer")
   private boolean uranium$copyFirst(
      ChunkSectionLayer layer, CompiledSectionMesh mesh, @Nullable ByteBuffer vertices, @Nullable ByteBuffer indices, Operation<Boolean> original
   ) {
      return RenderSystem.isOnRenderThread()
         ? original.call(layer, mesh, vertices, indices)
         : StagingPlaces.Copied.handIn(this.this$0, vertices, indices, () -> original.call(layer, mesh, vertices, indices));
   }
}
