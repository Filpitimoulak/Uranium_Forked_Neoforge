package dev.uranium.client.mixin.entities.render_prep;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.uranium.client.entity.FastEffects;
import dev.uranium.client.vertex.DirectVertices;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.renderer.feature.ShadowFeatureRenderer;
import net.minecraft.client.renderer.feature.ShadowFeatureRenderer.Submit;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ShadowFeatureRenderer.class)
@StandsInFor("net.minecraft.client.renderer.feature.ShadowFeatureRenderer.prepare")
abstract class ShadowFeatureRendererMixin {
   @WrapMethod(method = "prepare")
   private void uranium$directShadow(Submit submit, VertexConsumer builder, Operation<Void> original) {
      if (builder instanceof DirectVertices direct && direct.uranium$accepts(DefaultVertexFormat.ENTITY) && RenderSystem.isOnRenderThread()) {
         FastEffects.writeShadow(submit.pose(), submit.radius(), submit.pieces(), direct);
      } else {
         original.call(new Object[]{submit, builder});
      }
   }
}
