package dev.uranium.client.mixin.view.debug_text;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.hud.KeptFont;
import dev.uranium.client.hud.KeptText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.debug.DebugGroupContents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(DebugGroupContents.class)
abstract class DebugGroupContentsMixin {
   @ModifyVariable(method = "extract", at = @At("HEAD"), argsOnly = true)
   private Font uranium$fontThatRemembers(Font font) {
      return KeptText.fontFor(font);
   }

   @WrapOperation(
      method = "extract",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)V")
   )
   private void uranium$orderOnce(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color, boolean shadow, Operation<Void> original) {
      FormattedCharSequence order = font instanceof KeptFont kept ? kept.order(text) : null;
      if (order != null) {
         graphics.text(font, order, x, y, color, shadow);
      } else {
         original.call(graphics, font, text, x, y, color, shadow);
      }
   }

   @WrapOperation(
      method = "extract",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"
      )
   )
   private void uranium$orderOnce(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color, boolean shadow, Operation<Void> original) {
      FormattedCharSequence order = font instanceof KeptFont kept ? kept.order(text) : null;
      if (order != null) {
         graphics.text(font, order, x, y, color, shadow);
      } else {
         original.call(graphics, font, text, x, y, color, shadow);
      }
   }
}
