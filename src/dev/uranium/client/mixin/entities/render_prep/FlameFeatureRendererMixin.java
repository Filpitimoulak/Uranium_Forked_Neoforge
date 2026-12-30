package dev.uranium.client.mixin.entities.render_prep;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.uranium.client.entity.FastEffects;
import dev.uranium.client.vertex.DirectVertices;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.renderer.feature.FlameFeatureRenderer;
import net.minecraft.client.renderer.feature.FlameFeatureRenderer.Submit;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(FlameFeatureRenderer.class)
@StandsInFor("net.minecraft.client.renderer.feature.FlameFeatureRenderer.prepare")
abstract class FlameFeatureRendererMixin {
   @WrapMethod(method = "prepare")
   private void uranium$directFlame(Submit submit, VertexConsumer buffer, TextureAtlasSprite fire1, TextureAtlasSprite fire2, Operation<Void> original) {
      if (buffer instanceof DirectVertices direct && direct.uranium$accepts(DefaultVertexFormat.ENTITY) && RenderSystem.isOnRenderThread()) {
         FastEffects.writeFlame(submit.pose(), submit.entityRenderState(), submit.rotation(), direct, fire1, fire2);
      } else {
         original.call(new Object[]{submit, buffer, fire1, fire2});
      }
   }
}
