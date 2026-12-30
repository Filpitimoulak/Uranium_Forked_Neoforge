package dev.uranium.client.mixin.distant.land;

import dev.uranium.client.distant.DistantLand;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
   @Inject(method = "setupFog", at = @At("RETURN"))
   private void uranium$moveFog(
      Camera camera,
      int viewDistance,
      DeltaTracker deltaTracker,
      float darkenWorldAmount,
      ClientLevel level,
      boolean bossFog,
      CallbackInfoReturnable<FogData> cir
   ) {
      DistantLand.moveFog((FogData)cir.getReturnValue(), camera, viewDistance, level, deltaTracker.getGameTimeDeltaPartialTick(false));
   }
}
