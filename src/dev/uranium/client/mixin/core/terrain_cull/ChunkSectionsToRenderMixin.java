package dev.uranium.client.mixin.core.terrain_cull;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.uranium.client.terrain.TerrainGpuCuller;
import net.minecraft.client.Minecraft;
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
   @Inject(method = "renderGroup", at = @At("HEAD"), cancellable = true)
   private void uranium$gpuCullOpaque(
      ChunkSectionLayerGroup group,
      RenderPass renderPass,
      GpuSampler sampler,
      GpuTextureView atlas,
      @Nullable ImprovedFogTextures improvedFogTextures,
      boolean wireframe,
      boolean hasWaterMask,
      CallbackInfo ci
   ) {
      if (group == ChunkSectionLayerGroup.OPAQUE && !wireframe && (Object)this instanceof DrawIndirect indirect) {
         GpuTextureView lightmap = Minecraft.getInstance().gameRenderer.lightmap();
         if (TerrainGpuCuller.renderOpaque(indirect, renderPass, sampler, atlas, lightmap, improvedFogTextures, hasWaterMask)) {
            ci.cancel();
         }
      }
   }
}
