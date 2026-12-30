package dev.uranium.client.mixin.view.report_key;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.uranium.client.report.ReportKey;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The names over the heads of other players. */
@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
   @ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/Avatar;D)Z", at = @At("RETURN"))
   private boolean uranium$withoutName(boolean shows) {
      return shows && !ReportKey.isPicture();
   }
}
