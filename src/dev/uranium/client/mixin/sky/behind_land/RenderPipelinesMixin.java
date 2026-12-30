package dev.uranium.client.mixin.sky.behind_land;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.uranium.client.sky.SkyBehindLand;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RenderPipelines.class)
abstract class RenderPipelinesMixin {
   @ModifyReturnValue(method = "sky", at = @At("RETURN"))
   private static RenderPipeline uranium$testDepth(RenderPipeline pipeline) {
      return SkyBehindLand.tested(pipeline);
   }
}
