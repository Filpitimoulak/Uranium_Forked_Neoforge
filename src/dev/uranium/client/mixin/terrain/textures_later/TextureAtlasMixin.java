package dev.uranium.client.mixin.terrain.textures_later;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.uranium.client.texture.MovingAtlas;
import dev.uranium.client.texture.MovingTextures;
import dev.uranium.client.texture.TexturesAhead;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;

@StandsInFor({
      "net.minecraft.client.renderer.texture.TextureAtlas.cycleAnimationFrames",
      "net.minecraft.client.renderer.texture.TextureAtlas.uploadAnimationFrames",
      "net.minecraft.client.renderer.texture.SpriteContents$AnimationState.tick"
   })
@Mixin(TextureAtlas.class)
abstract class TextureAtlasMixin {
   @WrapMethod(method = "cycleAnimationFrames")
   private void uranium$countLater(Operation<Void> original) {
      MovingTextures moving = this instanceof MovingAtlas atlas ? atlas.uranium$moving() : null;
      if (moving != null && moving.tickLater()) {
         return;
      }

      TexturesAhead.counting(true);

      try {
         original.call();
      } finally {
         TexturesAhead.counting(false);
      }
   }
}
