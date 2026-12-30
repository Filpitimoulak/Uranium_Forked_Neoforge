package dev.uranium.client.texture;

import com.mojang.renderpearl.api.textures.GpuTextureView;

/** On the game's own state of a moving texture. */
public interface MovingState {
   /** The numbers and times of its frames, which the game keeps in classes nobody else can see. */
   void uranium$frames(int[] frames, int[] times, boolean blends);

   boolean uranium$blends();

   /** The picture of a step, or the one it turns into. */
   GpuTextureView uranium$picture(int frame, boolean next);

   /** Which step is drawn now: the frame, and how far it is on the way to the next one in thousandths, as the game counts it. */
   long uranium$step();

   /** The step the game will draw after its next tick, or -1 if there will be nothing to draw. */
   long uranium$nextStep();

   static long step(int frame, int thousandths) {
      return (long)frame << 32 | thousandths;
   }

   /** Empty again for every new owner. */
   long[] uranium$sets(Object owner, int levels);
}
