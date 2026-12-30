package dev.uranium.distant;

import dev.uranium.Uranium;
import dev.uranium.mixin.UraniumMixinPlugin;
import java.lang.reflect.Method;
import java.util.Arrays;
import net.minecraft.core.Vec3i;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.DistanceMetric;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.generator.EndIslandFunction;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;

/**
 * The outer islands of the End for far land. The game asks 625 chunks around every place whether an island begins there, each time with a noise, and neighbors
 * ask for nearly all the same chunks. Here each thread remembers the answers, 64 chunks in one number, and a place only works out the few chunks
 * that have an island. The formula and the order of its steps are the game's, so every value is the same to the last bit.
 */
record OuterIslands(EndIslandFunction like) implements LandFunction {
   /** So many chunks away an island still counts. */
   private static final int REACH = 12;
   private static final long WINDOW = (1L << 2 * REACH + 1) - 1L;
   /** Around the middle of the End there are none, in chunks. */
   private static final long EMPTY = 4096L;
   private static final int CHECKS = 24;
   /** The part of the settings. Only tests change it later. */
   static boolean on = UraniumMixinPlugin.states().isOn("distant.end_islands");
   private static final DfRewriteRule INLINE = new DfRewriteRule() {
      @Override
      public DensityFunction rewrite(DensityFunction function) {
         return INLINE_REFERENCE.rewrite(function).rewriteChildren(this);
      }
   };
   /** What the game's End is made of. A test compares it with the game. */
   private static final NoiseRouter END = end();

   private static NoiseRouter end() {
      DensityFunction middle = DensityFunctions.constant(100.0F).sub(DensityFunctions.distanceToPoint(Vec3i.ZERO, DistanceMetric.EUCLIDEAN));
      middle = DensityFunctions.sliceY(middle.clamp(-100.0F, 80.0F).sub(8.0F).mul(0.0078125F), 0);
      DensityFunction islands = DensityFunctions.cache(DensityFunctions.max(middle, DensityFunctions.endOuterIslands()));
      DensityFunction ground = DensityFunctions.add(islands, new BlendedNoise(0.25, 0.25, 80.0, 160.0, 4.0));
      ground = DensityFunctions.lerp(DensityFunctions.yClampedGradient(56, 312, 1.0F, 0.0F), -23.4375F, ground);
      ground = DensityFunctions.lerp(DensityFunctions.yClampedGradient(4, 32, 0.0F, 1.0F), -0.234375F, ground);
      ground = DensityFunctions.mul(DensityFunctions.blendDensity(ground), DensityFunctions.constant(0.64F));
      ground = DensityFunctions.add(DensityFunctions.linearUpscale(ground, 8, 4).squeeze(), DensityFunctions.beardifier());
      DensityFunction zero = DensityFunctions.zero();
      return new NoiseRouter(zero, zero, zero, islands, zero, zero, zero, ground);
   }

   /**
    * Whether these are the settings of the game's own End, number by number. An End that a data pack or a mod has changed can cost several times as much this way,
    * so there far land stays entirely as it was.
    */
   static boolean isGames(NoiseGeneratorSettings settings) {
      return settings.defaultFluid().isAir()
         && settings.noiseSettings().minY() == 0
         && settings.noiseSettings().height() == 128
         && settings.noiseRouter().rewrite(INLINE).equals(END);
   }

   static boolean isGames(ChunkGenerator generator) {
      return generator instanceof NoiseBasedChunkGenerator noise && isGames(noise.generatorSettings().value());
   }

   /** The same formulas with this function in place of the game's. The router itself if this isn't the game's own End or if another mod has changed the function. */
   static NoiseRouter in(RandomState state, NoiseGeneratorSettings settings) {
      NoiseRouter router = settings.noiseRouter();
      if (!on || !isGames(settings)) {
         return router;
      }

      NoiseRouter ours = router.rewrite(new DfRewriteRule() {
         @Override
         public DensityFunction rewrite(DensityFunction function) {
            DensityFunction inside = INLINE_REFERENCE.rewrite(function);
            if (inside instanceof EndIslandFunction game) {
               return new OuterIslands(game);
            }

            DensityFunction changed = inside.rewriteChildren(this);
            return changed == inside ? function : changed;
         }
      });
      try {
         if (new OuterIslands(new EndIslandFunction()).isRight(state)) {
            return ours;
         }

         Uranium.LOGGER.info("Another mod has changed the outer islands of the End, so distant land asks the game for each of them");
      } catch (RuntimeException | LinkageError e) {
         Uranium.LOGGER.warn("Distant land asks the game for each outer island of the End", e);
      }

      return router;
   }

   /** Nobody has changed the game's function, and some hundred places have the same value both ways. */
   private boolean isRight(RandomState state) {
      DensityFunction.CompileContext context = state.densityFunctionCompiler.context;
      DensitySampler game = this.like.compileSampler(context);
      if (isChanged(EndIslandFunction.class) || isChanged(game.getClass())) {
         return false;
      }

      DensitySampler ours = this.compileSampler(context);

      for (int i = 0; i < CHECKS * CHECKS; i++) {
         // Around the ring where the outer islands begin, and far out.
         int x = (i / CHECKS - CHECKS / 2) * 173 + (i % 2 == 0 ? 3 : 4000003);
         int z = (i % CHECKS - CHECKS / 2) * 173 - (i % 4 < 2 ? 5 : 7000005);
         if (Float.floatToRawIntBits(game.sampleValue(SamplerContext.EMPTY_UNCACHED, x, 0, z))
            != Float.floatToRawIntBits(ours.sampleValue(SamplerContext.EMPTY_UNCACHED, x, 0, z))) {
            return false;
         }
      }

      return true;
   }

   private static boolean isChanged(Class<?> type) {
      for (Method method : type.getDeclaredMethods()) {
         MixinMerged merged = method.getAnnotation(MixinMerged.class);
         if (merged != null && !merged.mixin().startsWith("dev.uranium.")) {
            return true;
         }
      }

      return false;
   }

   @Override
   public DensitySampler compileSampler(CompileContext context) {
      RandomSource random = context.createEndIslandRandom();
      random.consumeCount(17292);
      return new OuterIslands.Sampler(this.like.compileSampler(context), new SimplexNoise(random, true));
   }

   private static final class Sampler implements DensitySampler {
      private final DensitySampler game;
      private final ThreadLocal<OuterIslands.Known> known;

      Sampler(DensitySampler game, SimplexNoise noise) {
         this.game = game;
         this.known = ThreadLocal.withInitial(() -> new OuterIslands.Known(noise));
      }

      @Override
      public void sampleVolume(SamplerContext context, DensityBuffer output, DensityVolume volume) {
         OuterIslands.Known known = this.known.get();

         for (int x = 0; x < volume.sizeX(); x++) {
            for (int z = 0; z < volume.sizeZ(); z++) {
               float value = known.at(this.game, context, volume.blockX(x), volume.blockZ(z));
               output.setRange(volume.indexUnchecked(x, 0, z), volume.sizeY(), value);
            }
         }
      }

      @Override
      public float sampleValue(SamplerContext context, int x, int y, int z) {
         return this.known.get().at(this.game, context, x, z);
      }
   }

   /** What one thread has found out. Nothing in it ever gets old, because all of it only depends on the seed and the place. */
   private static final class Known {
      /** 64 rows of chunks, and 16 times 64 chunks in each. A piece of level 8 needs 25 rows at once and 10 numbers of each. */
      private static final int ROWS = 64;
      private static final int WORDS = 16;
      private static final int PLACES = 4096;
      /** Places so far from each other, in sections, have no chunk in common. Then the game's way takes fewer noises. */
      private static final int FAR = 4 * REACH + 4;
      private final SimplexNoise noise;
      private final long[] islands = new long[ROWS * WORDS];
      private final long[] islandsAt = new long[ROWS * WORDS];
      private final float[] values = new float[PLACES];
      private final long[] valuesAt = new long[PLACES];
      private int lastX;
      private int lastZ;

      Known(SimplexNoise noise) {
         this.noise = noise;
         // No place is there.
         Arrays.fill(this.islandsAt, Long.MIN_VALUE);
         Arrays.fill(this.valuesAt, Long.MIN_VALUE);
      }

      float at(DensitySampler game, SamplerContext context, int blockX, int blockZ) {
         // As the game divides: towards zero, on both sides of it.
         int sectionX = blockX / 8;
         int sectionZ = blockZ / 8;
         long place = (long)sectionX << 32 | sectionZ & 4294967295L;
         int i = (int)(place * -7046029254386353131L >>> 32 ^ place * 668265263L) >>> 20;
         if (this.valuesAt[i] != place) {
            boolean far = Math.abs((long)sectionX - this.lastX) > FAR || Math.abs((long)sectionZ - this.lastZ) > FAR;
            this.lastX = sectionX;
            this.lastZ = sectionZ;
            this.values[i] = far ? game.sampleValue(context, blockX, 0, blockZ) : (this.height(sectionX, sectionZ) - 8.0F) / 128.0F;
            this.valuesAt[i] = place;
         }

         return this.values[i];
      }

      private float height(int sectionX, int sectionZ) {
         int chunkX = sectionX / 2;
         int chunkZ = sectionZ / 2;
         int restX = sectionX % 2;
         int restZ = sectionZ % 2;
         int first = chunkZ - REACH;
         int word = first >> 6;
         int into = first & 63;
         float height = -100.0F;

         for (int x = -REACH; x <= REACH; x++) {
            long found = this.islands(chunkX + x, word) >>> into;
            if (into > 63 - 2 * REACH) {
               found |= this.islands(chunkX + x, word + 1) << 64 - into;
            }

            for (found &= WINDOW; found != 0L; found &= found - 1L) {
               int z = Long.numberOfTrailingZeros(found) - REACH;
               float size = (Math.abs((float)(chunkX + x)) * 3439.0F + Math.abs((float)(chunkZ + z)) * 147.0F) % 13.0F + 9.0F;
               float wayX = restX - x * 2;
               float wayZ = restZ - z * 2;
               float here = 100.0F - (float)Math.sqrt(wayX * wayX + wayZ * wayZ) * size;
               height = Math.max(height, Math.clamp(here, -100.0F, 80.0F));
            }
         }

         return height;
      }

      /** Which of 64 chunks have an island. */
      private long islands(int chunkX, int word) {
         int i = (chunkX & ROWS - 1) * WORDS + (word & WORDS - 1);
         long at = (long)chunkX << 32 | word & 4294967295L;
         if (this.islandsAt[i] != at) {
            long found = 0L;
            long x = chunkX;

            for (int bit = 0; bit < 64; bit++) {
               long z = ((long)word << 6) + bit;
               if (x * x + z * z > EMPTY && this.noise.get(x, z) < -0.9F) {
                  found |= 1L << bit;
               }
            }

            this.islands[i] = found;
            this.islandsAt[i] = at;
         }

         return this.islands[i];
      }
   }
}
