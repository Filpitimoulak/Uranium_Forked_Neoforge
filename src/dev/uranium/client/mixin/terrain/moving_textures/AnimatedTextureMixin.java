package dev.uranium.client.mixin.terrain.moving_textures;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.uranium.client.texture.MovingState;
import java.util.List;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.renderer.texture.SpriteContents$AnimatedTexture")
abstract class AnimatedTextureMixin {
   @Shadow
   @Final
   private List<?> frames;
   @Shadow
   @Final
   private boolean interpolateFrames;

   @Inject(method = "createAnimationState", at = @At("RETURN"))
   private void uranium$tellFrames(GpuBufferSlice uboSlice, int spriteUboSize, CallbackInfoReturnable<SpriteContents.AnimationState> cir) {
      int[] numbers = new int[this.frames.size()];
      int[] times = new int[numbers.length];

      for (int i = 0; i < numbers.length; i++) {
         FrameInfoAccessor frame = (FrameInfoAccessor)this.frames.get(i);
         numbers[i] = frame.uranium$index();
         times[i] = frame.uranium$time();
      }

      ((MovingState)cir.getReturnValue()).uranium$frames(numbers, times, this.interpolateFrames);
   }
}
