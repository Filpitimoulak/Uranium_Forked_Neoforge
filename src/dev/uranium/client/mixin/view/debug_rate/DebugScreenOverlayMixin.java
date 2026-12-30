package dev.uranium.client.mixin.view.debug_rate;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.hud.TextRate;
import java.util.Collections;
import java.util.Iterator;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugColumn;
import net.minecraft.client.gui.components.debug.DebugGroupContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugScreenOverlay.class)
abstract class DebugScreenOverlayMixin {
   @Shadow
   private boolean renderProfilerChart;
   @Shadow
   private boolean renderFpsCharts;
   @Shadow
   private boolean renderNetworkCharts;
   @Shadow
   @Final
   private DebugColumn leftColumn;
   @Unique
   private final TextRate uranium$rate = new TextRate();

   /** The game calls it whenever F3 is closed, hidden, or shows other entries. */
   @Inject(method = "clearColumnCache", at = @At("HEAD"))
   private void uranium$askAtOnce(CallbackInfo info) {
      this.uranium$rate.forget();
   }

   @Inject(
      method = "extractRenderState",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;nextStratum()V", ordinal = 0)
   )
   private void uranium$isItTime(GuiGraphicsExtractor graphics, CallbackInfo info) {
      this.uranium$rate.startFrame(graphics, this.renderProfilerChart, this.renderFpsCharts, this.renderNetworkCharts);
   }

   @ModifyExpressionValue(
      method = "extractRenderState",
      at = @At(value = "INVOKE", target = "Ljava/util/Collection;iterator()Ljava/util/Iterator;", ordinal = 0)
   )
   private Iterator<?> uranium$askNobody(Iterator<?> entries) {
      return this.uranium$rate.isBetween() ? Collections.emptyIterator() : entries;
   }

   @ModifyExpressionValue(
      method = "extractRenderState",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/debug/DebugScreenEntryList;isOverlayVisible()Z")
   )
   private boolean uranium$noHelpEither(boolean visible) {
      return visible && !this.uranium$rate.isBetween();
   }

   /** The columns remember which groups they had. */
   @WrapOperation(
      method = "extractRenderState",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/debug/DebugColumn;newFrame()V")
   )
   private void uranium$keepColumns(DebugColumn column, Operation<Void> original) {
      if (!this.uranium$rate.isBetween()) {
         original.call(column);
      }
   }

   @WrapOperation(
      method = "extractRenderState",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/components/debug/DebugColumn;add(Lnet/minecraft/client/gui/components/debug/DebugGroupContents;Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I)V"
      )
   )
   private void uranium$keepGroup(DebugColumn column, DebugGroupContents contents, GuiGraphicsExtractor graphics, Font font, int width, Operation<Void> original) {
      this.uranium$rate.add(contents, column == this.leftColumn ? DebugColumn.Side.LEFT : DebugColumn.Side.RIGHT, column.getHeightSoFar(), font, width);
      original.call(column, contents, graphics, font, width);
   }

   @Inject(
      method = "extractRenderState",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;nextStratum()V", ordinal = 1)
   )
   private void uranium$drawAgain(GuiGraphicsExtractor graphics, CallbackInfo info) {
      this.uranium$rate.drawAgain(graphics);
   }
}
