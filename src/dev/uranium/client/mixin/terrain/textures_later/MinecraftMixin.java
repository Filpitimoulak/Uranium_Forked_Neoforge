package dev.uranium.client.mixin.terrain.textures_later;

import dev.uranium.client.texture.TexturesAhead;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
   @Inject(method = "<clinit>", at = @At("TAIL"))
   private static void uranium$switchOn(CallbackInfo ci) {
      TexturesAhead.switchOnLater();
   }
}
