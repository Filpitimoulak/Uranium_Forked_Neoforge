package dev.uranium.client.mixin.menus.gui_size;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.uranium.client.view.GuiSize;
import dev.uranium.client.view.SmoothPixels;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.state.WindowRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import org.joml.Matrix3x2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GuiRenderer.class)
abstract class GuiRendererMixin {
   @Shadow
   private int cachedGuiScale;
   @Unique
   private double uranium$itemsFor = 1.0;

   @WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/Projection;setupOrtho(FFFFZ)V"))
   private void uranium$exactProjection(Projection projection, float near, float far, float width, float height, boolean invert, Operation<Void> original) {
      if (GuiSize.isBetween()) {
         WindowRenderState window = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState;
         original.call(new Object[]{projection, near, far, (float)(window.width / GuiSize.drawn()), (float)(window.height / GuiSize.drawn()), invert});
      } else {
         original.call(new Object[]{projection, near, far, width, height, invert});
      }
   }

   @Inject(method = "tryEnableScissor", at = @At("HEAD"), cancellable = true)
   private void uranium$exactScissor(ScreenRectangle rectangle, RenderPass pass, CallbackInfoReturnable<Boolean> info) {
      if (GuiSize.isBetween()) {
         WindowRenderState window = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState;
         int left = Math.max(0, GuiSize.pixel(rectangle.left()));
         int top = Math.max(0, GuiSize.pixel(rectangle.top()));
         int right = Math.min(GuiSize.pixel(rectangle.right()), window.width);
         int bottom = Math.min(GuiSize.pixel(rectangle.bottom()), window.height);
         boolean any = right > left && bottom > top;
         if (any) {
            pass.enableScissor(left, window.height - bottom, right - left, bottom - top);
         }

         info.setReturnValue(any);
      }
   }

   @Inject(method = "getGuiScaleInvalidatingItemAtlasIfChanged", at = @At("HEAD"))
   private void uranium$drawItemsAgain(CallbackInfoReturnable<Integer> info) {
      if (this.uranium$itemsFor != GuiSize.drawn()) {
         this.uranium$itemsFor = GuiSize.drawn();
         this.cachedGuiScale = 0;
      }
   }

   @ModifyArg(
      method = "prepareItemElements",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/render/GuiRenderer;prepareItemAtlas(Ljava/util/Set;I)Lnet/minecraft/client/gui/render/GuiItemAtlas;"
      ),
      index = 1
   )
   private int uranium$exactItems(int size) {
      return GuiSize.isBetween() ? (int)Math.round(16.0 * GuiSize.drawn()) : size;
   }

   @ModifyExpressionValue(
      method = "submitBlitFromItemAtlas",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/state/gui/GuiItemRenderState;pose()Lorg/joml/Matrix3x2f;")
   )
   private Matrix3x2f uranium$itemsStartAtPixels(Matrix3x2f pose, GuiItemRenderState item) {
      if (!GuiSize.isBetween()) {
         return pose;
      }

      float x = pose.m00() * item.x() + pose.m10() * item.y() + pose.m20();
      float y = pose.m01() * item.x() + pose.m11() * item.y() + pose.m21();
      Matrix3x2f moved = new Matrix3x2f(pose);
      moved.m20 = moved.m20 + GuiSize.toPixel(x);
      moved.m21 = moved.m21 + GuiSize.toPixel(y);
      return moved;
   }

   @ModifyExpressionValue(
      method = "addElementToMesh",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiPipeline;pipeline()Lcom/mojang/blaze3d/pipeline/RenderPipeline;")
   )
   private RenderPipeline uranium$evenLetters(RenderPipeline pipeline) {
      return GuiSize.isBetween() ? SmoothPixels.of(pipeline) : pipeline;
   }
}
