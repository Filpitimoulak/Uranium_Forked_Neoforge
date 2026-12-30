package dev.uranium.client.mixin.view.clear_vignette;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The vignette takes its color times the picture away from the picture. In bright places this color is black, so every pixel is read and written
 * back as it was. Only with the game's own shader: one of a resource pack may draw something with black too.
 */
@Mixin(Hud.class)
abstract class HudMixin {
   @Unique
   private static final int uranium$BLACK = 0xFF000000;
   /** Asking the resource packs takes time, and they change behind a loading screen. */
   @Unique
   private static final int uranium$ASK_EVERY = 100;
   @Unique
   private int uranium$frames;
   @Unique
   private boolean uranium$ownShader;

   @WrapOperation(
      method = "extractVignette",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIII)V"
      )
   )
   private void uranium$notIfNothing(
      GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier texture, int x, int y, float u, float v, int width, int height, int textureWidth,
      int textureHeight, int color, Operation<Void> original
   ) {
      if (color != uranium$BLACK || pipeline != GuiPipeline.VIGNETTE || !this.uranium$isOwnShader()) {
         original.call(graphics, pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight, color);
      }
   }

   @Unique
   private boolean uranium$isOwnShader() {
      if (this.uranium$frames++ % uranium$ASK_EVERY == 0) {
         this.uranium$ownShader = uranium$isOwn("shaders/core/position_tex_color.vsh") && uranium$isOwn("shaders/core/position_tex_color.fsh");
      }

      return this.uranium$ownShader;
   }

   @Unique
   private static boolean uranium$isOwn(String file) {
      return Minecraft.getInstance()
         .getResourceManager()
         .getResource(Identifier.withDefaultNamespace(file))
         .map(resource -> resource.sourcePackId().equals("vanilla"))
         .orElse(false);
   }
}
