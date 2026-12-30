package dev.uranium.client.mixin.menus.replace_vanilla_screens;

import dev.uranium.compat.PassesOn;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.menu.page.MenuStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.Panorama;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.PanoramaRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Panorama.class)
abstract class PanoramaMixin {
   @Unique
   private static final int uranium$BLACK = -16777216;

   @PassesOn("The player has chosen the look of Uranium's own menus.")
   @WrapWithCondition(
      method = "extractRenderState",
      at = @At(
         value = "FIELD",
         target = "Lnet/minecraft/client/renderer/state/gui/GuiRenderState;panoramaRenderState:Lnet/minecraft/client/renderer/state/gui/PanoramaRenderState;",
         opcode = 181
      )
   )
   private boolean uranium$noPanorama(GuiRenderState state, PanoramaRenderState panorama) {
      return !MenuStyle.isUranium();
   }

   @PassesOn("The player has chosen the look of Uranium's own menus.")
   @WrapOperation(
      method = "extractRenderState",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIII)V"
      )
   )
   private void uranium$black(
      GuiGraphicsExtractor graphics,
      GuiPipeline pipeline,
      Identifier texture,
      int x,
      int y,
      float u,
      float v,
      int width,
      int height,
      int sourceWidth,
      int sourceHeight,
      int textureWidth,
      int textureHeight,
      Operation<Void> original
   ) {
      if (MenuStyle.isUranium()) {
         graphics.fill(x, y, x + width, y + height, -16777216);
      } else {
         original.call(graphics, pipeline, texture, x, y, u, v, width, height, sourceWidth, sourceHeight, textureWidth, textureHeight);
      }
   }
}
