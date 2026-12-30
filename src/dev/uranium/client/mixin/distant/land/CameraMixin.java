package dev.uranium.client.mixin.distant.land;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.uranium.client.distant.DistantLand;
import dev.uranium.client.sky.CloudRange;
import dev.uranium.distant.LandView;
import net.minecraft.client.Camera;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
abstract class CameraMixin {
   @Shadow
   private @Nullable Level level;
   @Shadow
   private Vec3 position;

   @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"))
   private float uranium$seeFurther(float depthFar) {
      float land = DistantLand.farPlane();
      if (land == 0.0F || this.level == null) {
         return depthFar;
      }

      return Math.max(Math.max(depthFar, 1.1F * CloudRange.blocks()), LandView.farthest(land, this.position.y - this.level.getMinY()));
   }

   @ModifyExpressionValue(method = "createCullFrustum", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Camera;depthFar:F", opcode = 180))
   private float uranium$keepFrustumExact(float depthFar) {
      return DistantLand.isShown() ? Math.min(depthFar, 100000.0F) : depthFar;
   }
}
