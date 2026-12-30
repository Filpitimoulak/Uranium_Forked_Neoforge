package dev.uranium.client.mixin.terrain.seen_boxes;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.uranium.client.terrain.SeenBoxes;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender.DrawIndirect;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender.ImprovedFogTextures;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkSectionsToRender.class)
abstract class ChunkSectionsToRenderMixin {
   @Inject(method = "renderGroup", at = @At("RETURN"))
   private void uranium$drawWhatShows(
      ChunkSectionLayerGroup group,
      RenderPass renderPass,
      GpuSampler sampler,
      GpuTextureView atlas,
      @Nullable ImprovedFogTextures improvedFogTextures,
      boolean wireframe,
      boolean hasWaterMask,
      CallbackInfo ci
   ) {
      if (group == ChunkSectionLayerGroup.OPAQUE && (Object)this instanceof DrawIndirect chunks) {
         SeenBoxes.drawRest(chunks, renderPass, sampler, atlas, improvedFogTextures, wireframe, hasWaterMask);
      }
   }
}
