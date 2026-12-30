package dev.uranium.distant;

import java.util.Arrays;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.generator.ConstantFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.DistanceToPointFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.GradientFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.NoiseFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.ShiftNoiseFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.BinaryFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.BlendDensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.CacheFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.ClampFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.IntervalSelectFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.LerpFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.PowFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.RangeChoiceFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.RoundFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.SliceFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.SplineFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.UnaryFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.UpscaleFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.UpscaleFunction.Mode;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;

/**
 * Ground that lies in straight lines between samples 8 blocks apart, for single places of far land in worlds without a floor. Asked for one place, the game works out all eight
 * samples around it. The columns of level 3 lie in the middle between them, so each sample was worked out up to eight times: for four columns, and for two
 * heights of each. Here a thread remembers the samples of the last rows. They are the game's own, and what is made of them is its formula in its order.
 */
record Corners(UpscaleFunction like) implements LandFunction {
   private static final int ROWS = 4;
   private static final int COLUMNS = 64;

   /** The same formula with this in place of the smoothing. Only for parts of the game that work out each place alone: with them a sample is the same whoever asks for it. */
   static DensityFunction in(DensityFunction function) {
      return new DfRewriteRule() {
         @Override
         public DensityFunction rewrite(DensityFunction function) {
            DensityFunction inside = INLINE_REFERENCE.rewrite(function);
            return inside instanceof UpscaleFunction upscale && isLinear(upscale) && isPlain(upscale.input()) ? new Corners(upscale) : inside.rewriteChildren(this);
         }
      }.rewrite(function);
   }

   private static boolean isLinear(UpscaleFunction upscale) {
      return isLinear(upscale.x()) && isLinear(upscale.y()) && isLinear(upscale.z());
   }

   private static boolean isLinear(UpscaleFunction.Axis axis) {
      return axis.mode() == Mode.INTERPOLATE_LINEAR && axis.cellSize() % 4 == 0;
   }

   private static boolean isPlain(DensityFunction function) {
      boolean[] plain = {true};
      new DfRewriteRule() {
         @Override
         public DensityFunction rewrite(DensityFunction function) {
            DensityFunction inside = INLINE_REFERENCE.rewrite(function);
            switch (inside) {
               case ConstantFunction f -> {}
               case GradientFunction f -> {}
               case DistanceToPointFunction f -> {}
               case OuterIslands f -> {}
               case BlendedNoise f -> {}
               case NoiseFunction f -> inside.rewriteChildren(this);
               case ShiftNoiseFunction f -> {}
               case CacheFunction f -> inside.rewriteChildren(this);
               case SliceFunction f -> inside.rewriteChildren(this);
               case BinaryFunction f -> inside.rewriteChildren(this);
               case UnaryFunction f -> inside.rewriteChildren(this);
               case LerpFunction f -> inside.rewriteChildren(this);
               case ClampFunction f -> inside.rewriteChildren(this);
               case IntervalSelectFunction f -> inside.rewriteChildren(this);
               case RangeChoiceFunction f -> inside.rewriteChildren(this);
               case SplineFunction f -> inside.rewriteChildren(this);
               case PowFunction f -> inside.rewriteChildren(this);
               case RoundFunction f -> inside.rewriteChildren(this);
               case BlendDensityFunction f -> inside.rewriteChildren(this);
               default -> plain[0] = false;
            }

            return function;
         }
      }.rewrite(function);
      return plain[0];
   }

   /** The game prepares what is inside when it puts a formula together. */
   @Override
   public DensityFunction rewriteChildren(DfRewriteRule rule) {
      DensityFunction input = rule.rewrite(this.like.input());
      return input == this.like.input() ? this : new Corners(new UpscaleFunction(input, this.like.x(), this.like.y(), this.like.z()));
   }

   @Override
   public DensitySampler compileSampler(CompileContext context) {
      int tall = this.like.y().cellSize();
      int lowest = Math.floorDiv(context.verticalAnchors().minY(), tall);
      int layers = Math.ceilDiv(context.verticalAnchors().minY() + context.verticalAnchors().height(), tall) - lowest + 1;
      return new Corners.Sampler(
         this.like.compileSampler(context),
         this.like.input().compileSampler(context),
         this.like.x().cellSize(),
         tall,
         this.like.z().cellSize(),
         lowest,
         layers,
         ThreadLocal.withInitial(() -> new Corners.Known(layers))
      );
   }

   private record Sampler(DensitySampler game, DensitySampler input, int wideX, int tall, int wideZ, int lowest, int layers, ThreadLocal<Corners.Known> known) implements DensitySampler {
      @Override
      public void sampleVolume(SamplerContext context, DensityBuffer output, DensityVolume volume) {
         this.game.sampleVolume(context, output, volume);
      }

      @Override
      public float sampleValue(SamplerContext context, int x, int y, int z) {
         int inX = Math.floorMod(x, this.wideX);
         int inY = Math.floorMod(y, this.tall);
         int inZ = Math.floorMod(z, this.wideZ);
         int layer = Math.floorDiv(y, this.tall) - this.lowest;
         // On a sample itself the game asks in another way, whose last bits are others. Old chunks that others grow into aren't far land's.
         if (inX == 0 && inY == 0 && inZ == 0 || layer < 0 || layer >= this.layers - 1 || context.getField(Blender.CONTEXT_KEY) != null) {
            return this.game.sampleValue(context, x, y, z);
         }

         Corners.Known known = this.known.get();
         float low = this.between(context, known, x - inX, z - inZ, layer, inX, inZ);
         if (inY == 0) {
            // The higher samples count nothing here.
            return low;
         }

         float up = (float)inY / this.tall;
         return (1.0F - up) * low + up * this.between(context, known, x - inX, z - inZ, layer + 1, inX, inZ);
      }

      private float between(SamplerContext context, Corners.Known known, int x, int z, int layer, int inX, int inZ) {
         float alongX = (float)inX / this.wideX;
         float alongZ = (float)inZ / this.wideZ;
         float first = (1.0F - alongX) * this.corner(context, known, x, z, layer) + alongX * this.corner(context, known, x + this.wideX, z, layer);
         float second = (1.0F - alongX) * this.corner(context, known, x, z + this.wideZ, layer) + alongX * this.corner(context, known, x + this.wideX, z + this.wideZ, layer);
         return (1.0F - alongZ) * first + alongZ * second;
      }

      private float corner(SamplerContext context, Corners.Known known, int x, int z, int layer) {
         int i = (Math.floorDiv(x, this.wideX) & ROWS - 1) * COLUMNS + (Math.floorDiv(z, this.wideZ) & COLUMNS - 1);
         long place = (long)x << 32 | z & 4294967295L;
         if (known.at[i] != place) {
            known.at[i] = place;
            Arrays.fill(known.has, i * known.words, (i + 1) * known.words, 0L);
         }

         int word = i * known.words + (layer >> 6);
         if ((known.has[word] >>> layer & 1L) == 0L) {
            DensityVolume one = new DensityVolume(1, 1, 1, x, (layer + this.lowest) * this.tall, z);

            try (ScopedDensityBuffer buffer = context.acquireBuffer(one)) {
               this.input.sampleVolume(context, buffer, one);
               known.values[i * this.layers + layer] = buffer.get(0);
            }

            known.has[word] |= 1L << layer;
         }

         return known.values[i * this.layers + layer];
      }
   }

   private static final class Known {
      private final long[] at = new long[ROWS * COLUMNS];
      private final int words;
      private final long[] has;
      private final float[] values;

      Known(int layers) {
         this.words = Math.ceilDiv(layers, 64);
         this.has = new long[ROWS * COLUMNS * this.words];
         this.values = new float[ROWS * COLUMNS * layers];
         Arrays.fill(this.at, Long.MIN_VALUE);
      }
   }
}
