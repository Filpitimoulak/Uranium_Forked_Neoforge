package dev.uranium.client.mixin.view.water_mask;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.resource.ResourceDescriptor;
import com.mojang.blaze3d.resource.ResourceHandle;
import dev.uranium.client.vulkan.UnreadMask;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
   @WrapOperation(
      method = "render",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;createInternal(Ljava/lang/String;Lcom/mojang/blaze3d/resource/ResourceDescriptor;)Lcom/mojang/blaze3d/resource/ResourceHandle;"
      )
   )
   private ResourceHandle<?> uranium$isMaskRead(
      FrameGraphBuilder frame, String name, ResourceDescriptor<?> target, Operation<ResourceHandle<?>> original,
      @Local FeatureRenderDispatcher.PreparedFrame features
   ) {
      if (name.equals("water_mask")) {
         // The same question decides later which shader the ground gets.
         UnreadMask.set(target, features.hasAnyWaterMask());
      }

      return original.call(frame, name, target);
   }
}
