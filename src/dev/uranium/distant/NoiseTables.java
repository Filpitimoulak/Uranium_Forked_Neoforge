package dev.uranium.distant;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import net.minecraft.world.level.levelgen.synth.GradientNoise;
import net.minecraft.world.level.levelgen.synth.Noise;
import net.minecraft.world.level.levelgen.synth.NoiseStack;
import net.minecraft.world.level.levelgen.synth.SmearedPerlinNoise;
import net.minecraft.world.level.levelgen.synth.BlendedNoise.FbmSet;

final class NoiseTables {
   private static final int REPEAT = 256;
   static final int NUMBERS = 4;
   /** No noise, but a row in the same tables that tells the card which blocks its columns are. */
   private static final NoiseTables.Layer PLACE = new NoiseTables.Layer(null, 0, 0.0, 0.0, 0.0, 0.0F, false);
   private final Map<GradientNoise, Integer> tables = new IdentityHashMap<>();
   private final Map<NoiseTables.Use, String> known = new HashMap<>();
   private final Map<BlendedNoise, Integer> terrain = new HashMap<>();
   private final List<NoiseTables.Layer> layers = new ArrayList<>();
   private final int minY;
   private final int samples;
   private final int tall;

   NoiseTables(int minY, int samples, int tall) {
      this.minY = minY;
      this.samples = samples;
      this.tall = tall;
   }

   String add(Noise noise, double wide, double tall, boolean turned) {
      return this.known.computeIfAbsent(new NoiseTables.Use(noise, wide, tall, turned), use -> {
         int from = this.layers.size();
         this.addLayers(noise, wide, tall, turned);
         return from + ", " + this.layers.size();
      });
   }

   String add(BlendedNoise noise, FbmSet set) {
      double wide = 684.412 * noise.xzScale();
      double tall = 684.412 * noise.yScale();
      int low = this.terrain.computeIfAbsent(noise, key -> {
         int from = this.layers.size();
         this.addLayers(set.minLimitNoise(), wide, tall, false);
         this.addLayers(set.maxLimitNoise(), wide, tall, false);
         this.addLayers(set.mainNoise(), wide / noise.xzFactor(), tall / noise.yFactor(), false);
         return from;
      });
      int high = low + set.minLimitNoise().layers.length;
      int choice = high + set.maxLimitNoise().layers.length;
      int end = choice + set.mainNoise().layers.length;
      return "ivec2(" + low + ", " + high + "), ivec2(" + high + ", " + choice + "), ivec2(" + choice + ", " + end + ")";
   }

   /** The row with the first block of each piece and the blocks between two columns. It is only there if a formula asks for it. */
   int place() {
      int at = this.layers.indexOf(PLACE);
      if (at < 0) {
         at = this.layers.size();
         this.layers.add(PLACE);
      }

      return at;
   }

   private void addLayers(Noise noise, double wide, double tall, boolean turned) {
      if (noise instanceof NoiseStack stack) {
         for (NoiseStack.Layer layer : stack.layers) {
            if (!(layer.noise() instanceof GradientNoise gradient)) {
               throw new UnsupportedOperationException(layer.noise().toString());
            }

            int var14 = this.tables.computeIfAbsent(gradient, key -> this.tables.size());
            this.layers
               .add(new NoiseTables.Layer(gradient, var14, wide * layer.frequency(), tall * layer.frequency(), layer.frequency(), layer.amplitude(), turned));
         }
      } else {
         throw new UnsupportedOperationException(noise.toString());
      }
   }

   int count() {
      return this.layers.size();
   }

   int samples() {
      return this.samples;
   }

   void writeHashes(ByteBuffer out) {
      byte[] all = new byte[this.hashBytes()];
      this.tables.forEach((noise, table) -> {
         for (int i = 0; i < 256; i++) {
            all[(table * 256 + i) * 2] = noise.perms[i];
            all[(table * 256 + i) * 2 + 1] = noise.perms[i + 1 & 0xFF];
         }
      });
      out.put(all);
   }

   int hashBytes() {
      return this.tables.size() * 256 * 2;
   }

   void writeLayers(FloatBuffer out, int step) {
      for (NoiseTables.Layer layer : this.layers) {
         if (layer == PLACE) {
            out.put(step).put(0.0F).put(0.0F).put(0.0F);
            continue;
         }

         out.put((float)(layer.wide * step % 256.0));
         out.put((float)layer.frequency);
         out.put(layer.strength);
         out.put(layer.turned ? -1 - layer.table : layer.table);
      }
   }

   void writeHeights(FloatBuffer out) {
      for (NoiseTables.Layer layer : this.layers) {
         for (int sample = 0; sample < this.samples; sample++) {
            if (layer == PLACE) {
               out.put(0.0F).put(0.0F).put(0.0F).put(0.0F);
               continue;
            }

            double original = (this.minY + sample * this.tall) * layer.tall;
            double place = layer.turned ? layer.noise.offsetZ : original + layer.noise.offsetY;
            double whole = Math.floor(place);
            double rest = place - whole;
            double smeared = rest;
            if (layer.noise instanceof SmearedPerlinNoise noise) {
               double limit = original >= 0.0 && original < rest ? original : rest;
               smeared = rest - Math.floor(limit / noise.fudgeYScale + 1.0E-7F) * noise.fudgeYScale;
            }

            out.put(cell(whole));
            out.put((float)rest);
            out.put((float)smeared);
            out.put(0.0F);
         }
      }
   }

   void writeOrigins(FloatBuffer out, int blockX, int blockZ) {
      for (NoiseTables.Layer layer : this.layers) {
         if (layer == PLACE) {
            // The first column of a piece stands on a multiple of 4 at every level, so a float has it exactly up to 67 million blocks from the middle.
            out.put(blockX).put(blockZ).put(0.0F).put(0.0F);
            continue;
         }

         GradientNoise noise = layer.noise;
         double first = layer.turned ? blockZ * layer.wide + noise.offsetX : blockX * layer.wide + noise.offsetX;
         double second = layer.turned ? blockX * layer.wide + noise.offsetY : blockZ * layer.wide + noise.offsetZ;
         double wholeFirst = Math.floor(first);
         double wholeSecond = Math.floor(second);
         out.put(cell(wholeFirst));
         out.put((float)(first - wholeFirst));
         out.put(cell(wholeSecond));
         out.put((float)(second - wholeSecond));
      }
   }

   private static float cell(double whole) {
      return (float)(whole - Math.floor(whole / 256.0) * 256.0);
   }

   private record Layer(GradientNoise noise, int table, double wide, double tall, double frequency, float strength, boolean turned) {
   }

   private record Use(Noise noise, double wide, double tall, boolean turned) {
   }
}
