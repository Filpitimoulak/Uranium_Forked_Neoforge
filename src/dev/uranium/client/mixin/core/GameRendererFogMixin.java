package dev.uranium.client.mixin.core;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.uranium.client.sky.Fog;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The game notes here that a boss makes fog, and then draws no sky. Distant land goes by the same note. */
@Mixin(value = GameRenderer.class, priority = 1500)
abstract class GameRendererFogMixin {
   @ModifyExpressionValue(
      method = "extractCamera",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/BossHealthOverlay;shouldCreateWorldFog()Z"),
      require = 0
   )
   private boolean uranium$noFogFromBosses(boolean fog) {
      return fog && Fog.isBossShown();
   }
}
