package dev.uranium.client.mixin.chunks.arriving;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.client.chunk.Helpings;
import dev.uranium.client.chunk.LightHelpings;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
   @Unique
   private final Helpings uranium$helpings = new Helpings();

   @Inject(method = "pollLightUpdates", at = @At("HEAD"))
   private void uranium$nextFrame(CallbackInfo ci) {
      this.uranium$helpings.nextFrame(Util.getNanos());
   }

   /** From 1,000 on the game takes all of them, and that stays. */
   @ModifyExpressionValue(method = "pollLightUpdates", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(II)I"))
   private int uranium$byTheClock(int game, @Local(ordinal = 0) int waiting) {
      return LightHelpings.count(this.uranium$helpings, waiting, game);
   }
}
