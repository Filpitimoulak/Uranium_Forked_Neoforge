package dev.uranium.client.mixin.menus.replace_vanilla_screens;

import dev.uranium.client.menu.page.StartupScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LoadingOverlay.class)
abstract class LoadingOverlayMixin {
   @Shadow
   @Final
   private Minecraft minecraft;
   @Shadow
   @Final
   private boolean fadeIn;
   @Shadow
   private float currentProgress;
   @Shadow
   private long fadeOutStart;

   @Inject(method = "<init>", at = @At("TAIL"))
   private void uranium$beginStartup(CallbackInfo info) {
      StartupScreen.begin(!this.fadeIn && !this.minecraft.isGameLoadFinished(), Util.getMillis());
   }

   @Inject(method = "isReadyToFadeOut", at = @At("HEAD"), cancellable = true)
   private void uranium$noReloadStall(CallbackInfoReturnable<Boolean> info) {
      if (StartupScreen.isActive() && !StartupScreen.isStartup()) {
         info.setReturnValue(true);
      }
   }

   @Inject(method = "update", at = @At("TAIL"))
   private void uranium$dismissWhenDone(DeltaTracker deltaTracker, CallbackInfo info) {
      this.uranium$dismissIfDone();
   }

   @Inject(method = "tick", at = @At("TAIL"))
   private void uranium$dismissOnTickWhenDone(CallbackInfo info) {
      this.uranium$dismissIfDone();
   }

   @Unique
   private void uranium$dismissIfDone() {
      if (this.minecraft.gui.overlay() == (Object)this
         && StartupScreen.isActive()
         && StartupScreen.shouldDismiss(this.minecraft, this.fadeOutStart, Util.getMillis())) {
         this.minecraft.gui.setOverlay(null);
      }
   }

   @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
   private void uranium$drawStartupScreen(GuiGraphicsExtractor graphics, CallbackInfo info) {
      if (StartupScreen.extract(this.minecraft, graphics, this.currentProgress, this.fadeOutStart, Util.getMillis())) {
         info.cancel();
      }
   }
}
