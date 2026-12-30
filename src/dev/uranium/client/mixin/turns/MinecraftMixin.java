package dev.uranium.client.mixin.turns;

import dev.uranium.client.timer.Turns;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only there with -Duranium.turns. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
   private static final String SUBMIT = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V";

   @Inject(method = "tick", at = @At("HEAD"))
   private void uranium$tick(CallbackInfo ci) {
      Turns.tick();
   }

   @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = SUBMIT))
   private void uranium$endFrame(CallbackInfo ci) {
      Turns.beforeSubmit();
   }

   @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = SUBMIT, shift = Shift.AFTER))
   private void uranium$betweenFrames(CallbackInfo ci) {
      Turns.betweenFrames();
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void uranium$writeTurns(CallbackInfo ci) {
      Turns.close();
   }
}
