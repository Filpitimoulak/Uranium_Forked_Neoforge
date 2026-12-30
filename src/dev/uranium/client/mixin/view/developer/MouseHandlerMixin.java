package dev.uranium.client.mixin.view.developer;

import dev.uranium.compat.PassesOn;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
   @Shadow
   @Final
   private Minecraft minecraft;

   @PassesOn("Only at a speed that the game itself never gives.")
   @WrapOperation(method = "onScroll", at = @At(value = "INVOKE", target = "Ljava/lang/Math;clamp(FFF)F"))
   private float uranium$keepFlySpeed(float wanted, float least, float most, Operation<Float> original) {
      float now = this.minecraft.player.getAbilities().getFlyingSpeed();
      return now > most ? Math.clamp(now + (wanted - now) * now / 0.05F, most, 50.0F) : (Float)original.call(new Object[]{wanted, least, most});
   }
}
