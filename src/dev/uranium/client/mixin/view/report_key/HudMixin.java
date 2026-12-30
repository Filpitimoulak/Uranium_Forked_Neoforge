package dev.uranium.client.mixin.view.report_key;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.uranium.client.report.ReportKey;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Names of players and servers stand there. */
@Mixin(Hud.class)
abstract class HudMixin {
   @Inject(method = {"extractChat", "extractScoreboardSidebar", "extractTitle"}, at = @At("HEAD"), cancellable = true)
   private void uranium$leaveOut(CallbackInfo ci) {
      if (ReportKey.isPicture()) {
         ci.cancel();
      }
   }

   @WrapWithCondition(
      method = "extractRenderState",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"
      )
   )
   private boolean uranium$leaveOutPlayers(PlayerTabOverlay list, GuiGraphicsExtractor graphics) {
      return !ReportKey.isPicture();
   }
}
