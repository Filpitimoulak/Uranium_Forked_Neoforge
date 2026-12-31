package dev.uranium.client.mixin.view.report_key;

import dev.uranium.client.report.ReportKey;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Names of players stand there. Held here and not where the hud calls it, as NeoForge calls it from a list of layers. */
@Mixin(PlayerTabOverlay.class)
abstract class PlayerTabOverlayMixin {
   @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
   private void uranium$leaveOutPlayers(CallbackInfo ci) {
      if (ReportKey.isPicture()) {
         ci.cancel();
      }
   }
}
