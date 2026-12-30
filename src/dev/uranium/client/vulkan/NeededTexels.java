package dev.uranium.client.vulkan;

import net.minecraft.resources.Identifier;

/**
 * With the texture filter RGSS the game reads the texture of a block nine times for every pixel and then mixes the results: four places in two sizes
 * of the texture, and the nearest texel. Close to the player the first eight count nothing, further away the last one, and where a texel is as large as
 * a pixel the smaller size. Here the shader asks first and leaves out what would be multiplied by zero. The numbers it mixes stay the same.
 */
public final class NeededTexels {
   private static final Identifier SAMPLING = Identifier.withDefaultNamespace("texture_sampling.glsl");
   /** Every piece of the game's own text and what stands there with us. If one of them isn't there exactly once, a resource pack has its own way and keeps it. */
   private static final String[][] CHANGES = {
      {
         "    float blendFactor = smoothstep(transitionStart, transitionEnd, maxTexelSize);\n",
         "    float blendFactor = smoothstep(transitionStart, transitionEnd, maxTexelSize);\n    if (blendFactor <= 0.0) {\n        return sampleNearest(source, uv, pixelSize, du, dv, texelScreenSize);\n    }\n"
      },
      {
         "        rgssColorHigh += textureLod(source, sampleUV, mipLevelHigh);\n",
         "        if (mipBlend > 0.0) {\n            rgssColorHigh += textureLod(source, sampleUV, mipLevelHigh);\n        }\n"
      },
      {
         "    vec4 nearestColor = sampleNearest(source, uv, pixelSize, du, dv, texelScreenSize);\n",
         "    vec4 nearestColor = vec4(0.0);\n    if (blendFactor < 1.0) {\n        nearestColor = sampleNearest(source, uv, pixelSize, du, dv, texelScreenSize);\n    }\n"
      }
   };

   private NeededTexels() {
   }

   public static String change(Identifier id, String source) {
      if (!id.equals(SAMPLING)) {
         return source;
      }

      String changed = source.replace("\r\n", "\n");

      for (String[] change : CHANGES) {
         int place = changed.indexOf(change[0]);
         if (place < 0 || changed.indexOf(change[0], place + 1) >= 0) {
            return source;
         }

         changed = changed.substring(0, place) + change[1] + changed.substring(place + change[0].length());
      }

      return changed;
   }
}
