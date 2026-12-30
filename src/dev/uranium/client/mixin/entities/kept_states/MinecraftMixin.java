package dev.uranium.client.mixin.entities.kept_states;

import dev.uranium.client.entity.KeptStates;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
   @Inject(method = "tick", at = @At("HEAD"))
   private void uranium$aTick(CallbackInfo ci) {
      KeptStates.somethingHappened();
   }
}
