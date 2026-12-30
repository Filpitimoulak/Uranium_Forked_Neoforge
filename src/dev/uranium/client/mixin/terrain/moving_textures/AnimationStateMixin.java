package dev.uranium.client.mixin.terrain.moving_textures;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.uranium.client.texture.MovingState;
import dev.uranium.compat.StandsInFor;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@StandsInFor("net.minecraft.client.renderer.texture.SpriteContents$AnimationState.drawToAtlas")
@Mixin(SpriteContents.AnimationState.class)
abstract class AnimationStateMixin implements MovingState {
   @Shadow
   private int frame;
   @Shadow
   private int subFrame;
   @Shadow
   @Final
   private Int2ObjectMap<GpuTextureView> frameTexturesByIndex;
   @Unique
   private int[] uranium$frames;
   @Unique
   private int[] uranium$times;
   @Unique
   private boolean uranium$blends;
   @Unique
   private @Nullable Object uranium$owner;
   @Unique
   private long[] uranium$sets;

   @Override
   public void uranium$frames(int[] frames, int[] times, boolean blends) {
      this.uranium$frames = frames;
      this.uranium$times = times;
      this.uranium$blends = blends;
   }

   @Override
   public boolean uranium$blends() {
      return this.uranium$blends;
   }

   @Override
   public GpuTextureView uranium$picture(int frame, boolean next) {
      return (GpuTextureView)this.frameTexturesByIndex.get(this.uranium$frames[next ? (frame + 1) % this.uranium$frames.length : frame]);
   }

   @Override
   public long uranium$step() {
      return this.uranium$step(this.frame, this.subFrame);
   }

   /** The same as tick() and needsToDraw(), without changing anything. */
   @Override
   public long uranium$nextStep() {
      int part = this.subFrame + 1;
      if (part < this.uranium$times[this.frame]) {
         return this.uranium$blends ? this.uranium$step(this.frame, part) : -1L;
      }

      int next = (this.frame + 1) % this.uranium$frames.length;
      return this.uranium$blends || this.uranium$frames[this.frame] != this.uranium$frames[next] ? this.uranium$step(next, 0) : -1L;
   }

   @Unique
   private long uranium$step(int frame, int part) {
      float progress = (float)part / this.uranium$times[frame];
      return MovingState.step(frame, (int)(progress * 1000.0F));
   }

   @Override
   public long[] uranium$sets(Object owner, int levels) {
      if (this.uranium$owner != owner) {
         this.uranium$owner = owner;
         this.uranium$sets = new long[this.uranium$frames.length * levels];
      }

      return this.uranium$sets;
   }
}
