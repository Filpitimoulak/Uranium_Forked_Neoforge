package dev.uranium.client.mixin.view.developer;

import dev.uranium.client.developer.Developer;
import dev.uranium.client.timer.FrameTimes;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
   private static final String SUBMIT = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V";

   @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = SUBMIT))
   private void uranium$endTimes(CallbackInfo ci) {
      FrameTimes.beforeSubmit();
   }

   @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = SUBMIT, shift = Shift.AFTER))
   private void uranium$betweenTimes(CallbackInfo ci) {
      FrameTimes.betweenFrames();
   }

   @Inject(method = "renderFrame", at = @At("HEAD"))
   private void uranium$beforeFrame(CallbackInfo ci) {
      Developer.beforeFrame();
   }

   @Inject(method = "renderFrame", at = @At("RETURN"))
   private void uranium$afterFrame(CallbackInfo ci) {
      Developer.afterFrame();
   }
}
