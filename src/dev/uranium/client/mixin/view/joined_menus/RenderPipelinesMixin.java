package dev.uranium.client.mixin.view.joined_menus;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.pipeline.PipelineCache;
import dev.uranium.client.vulkan.MenusInWorld;
import java.util.stream.Stream;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RenderPipelines.class)
abstract class RenderPipelinesMixin {
   @ModifyReturnValue(method = "dynamicPipelinesToPrecompile", at = @At("RETURN"))
   private static Stream<PipelineCache.Key> uranium$bothKinds(Stream<PipelineCache.Key> keys) {
      return MenusInWorld.withWorldKind(keys);
   }
}
