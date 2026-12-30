package dev.uranium.client.mixin.timers;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.pipeline.PipelineBuilder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout.Subpass;
import dev.uranium.client.timer.PassTimers;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(PipelineBuilder.class)
abstract class PipelineBuilderMixin {
   @WrapMethod(
      method = "compilePipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout$Subpass;Lcom/mojang/blaze3d/pipeline/ShaderSource;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline$Pending;"
   )
   private CompiledRenderPipeline.Pending uranium$timeCompiling(
      RenderPipeline pipeline, Subpass subpass, ShaderSource source, Operation<CompiledRenderPipeline.Pending> original
   ) {
      PassTimers.pipelineCompiled();
      PassTimers.enterCompiling();

      try {
         return original.call(pipeline, subpass, source);
      } finally {
         PassTimers.leave();
      }
   }
}
