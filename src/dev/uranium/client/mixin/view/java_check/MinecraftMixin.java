package dev.uranium.client.mixin.view.java_check;

import dev.uranium.client.javacheck.JavaNotice;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
   @Inject(method = "tick", at = @At("TAIL"))
   private void uranium$lookAtJava(CallbackInfo info) {
      JavaNotice.tick((Minecraft)(Object)this);
   }
}
