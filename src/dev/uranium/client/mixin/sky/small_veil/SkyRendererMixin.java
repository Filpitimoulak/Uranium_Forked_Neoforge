package dev.uranium.client.mixin.sky.small_veil;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.uranium.client.sky.VeilArea;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin {
   @Inject(method = "render", at = @At("HEAD"))
   private void uranium$begin(SkyRenderState state, RenderPass pass, Vector4f fogColor, CallbackInfo ci) {
      VeilArea.begin(state);
   }

   @Inject(method = "applyCelestialBodyTransform", at = @At("RETURN"))
   private void uranium$remember(PoseStack pose, float height, float scale, CallbackInfoReturnable<Matrix4f> cir) {
      VeilArea.body(cir.getReturnValue());
   }

   @WrapMethod(method = "renderSkyOccluder")
   private void uranium$onlyWhereNeeded(RenderPass pass, Vector4f color, Operation<Void> original) {
      if (!VeilArea.draw(pass, color, () -> original.call(pass, color))) {
         original.call(pass, color);
      }
   }
}
