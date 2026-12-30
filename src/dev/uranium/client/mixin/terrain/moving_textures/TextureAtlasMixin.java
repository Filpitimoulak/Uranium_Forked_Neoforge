package dev.uranium.client.mixin.terrain.moving_textures;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.uranium.client.texture.MovingAtlas;
import dev.uranium.client.texture.MovingTextures;
import java.util.List;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureAtlas.class)
abstract class TextureAtlasMixin implements MovingAtlas {
   @Shadow
   private List<SpriteContents.AnimationState> animatedTexturesStates;
   @Shadow
   @Final
   private Identifier location;
   @Shadow
   private GpuTextureView[] mipViews;
   @Unique
   private @Nullable MovingTextures uranium$moving;

   @Override
   public @Nullable MovingTextures uranium$moving() {
      return this.uranium$moving;
   }

   @WrapMethod(method = "uploadAnimationFrames")
   private void uranium$keepSets(Operation<Void> original) {
      if (this.uranium$moving == null && !this.animatedTexturesStates.isEmpty()) {
         this.uranium$moving = MovingTextures.create();
      }

      if (this.uranium$moving == null || !this.uranium$moving.draw(this.animatedTexturesStates, this.mipViews, this.location)) {
         original.call();
      }
   }

   @Inject(method = "clearTextureData", at = @At("TAIL"))
   private void uranium$forgetSets(CallbackInfo ci) {
      if (this.uranium$moving != null) {
         this.uranium$moving.close();
         this.uranium$moving = null;
      }
   }
}
