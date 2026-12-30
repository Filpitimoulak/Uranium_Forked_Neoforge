package dev.uranium.client.mixin.core;

import dev.uranium.client.sky.CloudRange;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.uranium.client.sky.Fog;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AtmosphericFogEnvironment.class, priority = 1500)
abstract class AtmosphericFogEnvironmentMixin {
   @ModifyExpressionValue(
      method = "setupFog",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/BossHealthOverlay;shouldCreateWorldFog()Z"),
      require = 0
   )
   private boolean uranium$noFogFromBosses(boolean fog) {
      return fog && Fog.isBossShown();
   }

   /** Clouds that reach further also fade later. A dimension that lets them end early keeps that, 2048 is the usual value. */
   @Inject(
      method = "setupFog",
      at = @At(
         value = "FIELD",
         target = "Lnet/minecraft/client/renderer/fog/FogData;cloudEnd:F",
         opcode = Opcodes.PUTFIELD,
         ordinal = 0,
         shift = Shift.AFTER
      ),
      require = 0
   )
   private void uranium$fadeCloudsLater(FogData fog, Camera camera, ClientLevel level, float renderDistance, DeltaTracker deltaTracker, CallbackInfo ci) {
      int own = Minecraft.getInstance().options.cloudRange().get() * 16;
      if (fog.cloudEnd >= Math.min(own, 2048)) {
         fog.cloudEnd = CloudRange.of(fog.cloudEnd);
      }
   }
}
