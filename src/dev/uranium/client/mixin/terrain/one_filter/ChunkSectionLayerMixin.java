package dev.uranium.client.mixin.terrain.one_filter;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.uranium.client.vulkan.OneFilter;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkSectionLayer.class)
abstract class ChunkSectionLayerMixin {
   @ModifyReturnValue(method = "pipeline", at = @At("RETURN"))
   private RenderPipeline uranium$answerKnown(RenderPipeline pipeline) {
      return OneFilter.of(pipeline);
   }
}
