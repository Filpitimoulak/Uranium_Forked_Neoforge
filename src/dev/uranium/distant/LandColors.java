package dev.uranium.distant;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

public interface LandColors {
   int TEXTURED = 32768;

   int top(BlockState var1, Holder<Biome> var2, int var3, int var4);

   int side(BlockState var1, Holder<Biome> var2, int var3, int var4);

   /** The side that looks this way, a direction of LandQuads. Only differs from side for blocks that don't look the same from everywhere, like huge mushrooms. */
   default int side(BlockState block, Holder<Biome> biome, int x, int z, int direction) {
      return this.side(block, biome, x, z);
   }

   int water(BlockState var1, Holder<Biome> var2, int var3, int var4, int var5, int var6);

   int clear(BlockState var1, Holder<Biome> var2, int var3, int var4);

   int below(int var1, int var2);

   /** What LandMesher.bed gives, as if the water were only as deep as looks, but as bright as before: one can look into it, and from afar it is like the water around it. */
   default int bedAt(int bed, int looks) {
      return bed & ~15 | looks;
   }

   int mix(int var1, int var2, float var3);

   /** The mean of the first count colors, each as often as its share says. Never has a texture. */
   default int mean(int[] colors, int[] shares, int count) {
      int color = colors[0];
      int all = shares[0];

      for (int i = 1; i < count; i++) {
         all += shares[i];
         color = this.mix(color, colors[i], (float)shares[i] / all);
      }

      return color;
   }

   /**
    * What one sees from afar of things that lie side by side, too small to tell apart: their light is added, not their numbers in a picture, as the eye does it.
    * The shares are parts of the whole. Less than 1 together is darker. Never has a texture.
    */
   default int together(int[] colors, float[] shares, int count) {
      float red = 0.0F;
      float green = 0.0F;
      float blue = 0.0F;

      for (int i = 0; i < count; i++) {
         int color = this.mix(colors[i], colors[i], 0.0F);
         red += LIGHT[color >> 10 & 31] * shares[i];
         green += LIGHT[color >> 5 & 31] * shares[i];
         blue += LIGHT[color & 31] * shares[i];
      }

      return packed(red) << 10 | packed(green) << 5 | packed(blue);
   }

   /** How much light each of the 32 steps of a color is. */
   float[] LIGHT = light();

   private static float[] light() {
      float[] light = new float[32];

      for (int i = 0; i < light.length; i++) {
         float value = i / 31.0F;
         light[i] = value <= 0.04045F ? value / 12.92F : (float)Math.pow((value + 0.055F) / 1.055F, 2.4);
      }

      return light;
   }

   /** From this much light on, the next step is the closer one. */
   float[] NEXT_STEP = nextStep();

   private static float[] nextStep() {
      float[] light = new float[31];

      for (int i = 0; i < light.length; i++) {
         float value = (i + 0.5F) / 31.0F;
         light[i] = value <= 0.04045F ? value / 12.92F : (float)Math.pow((value + 0.055F) / 1.055F, 2.4);
      }

      return light;
   }

   private static int packed(float light) {
      int step = 0;

      for (int half = 16; half > 0; half >>= 1) {
         step += light >= NEXT_STEP[step + half - 1] ? half : 0;
      }

      return step;
   }

   /** For the faces of Hangings, -1 if there is no texture for it. */
   default int hanging(BlockState block, Holder<Biome> biome, int x, int z) {
      return -1;
   }

   /** The faces of a block with a shape of its own, see Shapes. */
   default List<Shapes.Face> faces(BlockState block, Holder<Biome> biome, int x, int z) {
      return List.of();
   }

   /** The same for the head of a sunflower, which looks to the east. */
   default int head(BlockState block, boolean front, Holder<Biome> biome, int x, int z) {
      return -1;
   }

   /** Before a piece is made: whether plants stand on its grass. Then the share of plants on the ground isn't needed close by. */
   default void planted(boolean planted) {
   }

   /** Before a piece is made: the mixed colors where biomes meet, null for the plain ones of each biome. */
   default void blended(@Nullable BlendedColors blended) {
   }

   static int pack(int red, int green, int blue) {
      return Math.min(31, (red * 31 + 127) / 255) << 10 | Math.min(31, (green * 31 + 127) / 255) << 5 | Math.min(31, (blue * 31 + 127) / 255);
   }
}
