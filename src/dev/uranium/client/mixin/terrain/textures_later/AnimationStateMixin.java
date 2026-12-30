package dev.uranium.client.mixin.terrain.textures_later;

import dev.uranium.client.texture.TexturesAhead;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpriteContents.AnimationState.class)
abstract class AnimationStateMixin {
   @Inject(method = "tick", at = @At("HEAD"))
   private void uranium$moved(CallbackInfo ci) {
      TexturesAhead.moved();
   }
}
