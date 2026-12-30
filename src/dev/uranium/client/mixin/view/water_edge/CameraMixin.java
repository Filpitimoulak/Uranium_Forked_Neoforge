package dev.uranium.client.mixin.view.water_edge;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.uranium.client.view.WaterEdge;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
abstract class CameraMixin {
   @ModifyExpressionValue(method = "update", at = @At(value = "CONSTANT", args = "floatValue=0.05"))
   private float uranium$drawCloseWater(float nearest) {
      return WaterEdge.nearest(nearest, (Camera)(Object)this);
   }

   @ModifyExpressionValue(method = "getNearPlane", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/Projection;zNear()F"))
   private float uranium$measureAsUsual(float nearest) {
      return nearest == WaterEdge.CLOSE ? Camera.PROJECTION_Z_NEAR : nearest;
   }
}
