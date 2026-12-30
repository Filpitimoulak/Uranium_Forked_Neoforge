package dev.uranium.generation.sky;

import com.google.common.collect.MapMaker;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions.HolderHolder;
import net.minecraft.world.level.levelgen.densityfunction.DensitySamplerSet;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.TilingMode;
import net.minecraft.world.level.levelgen.densityfunction.generator.ConstantFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.GradientFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.SimpleDensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.BinaryFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.BlendDensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.CacheFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.LerpFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.RangeChoiceFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.UnaryFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.UpscaleFunction;
import net.minecraft.world.level.levelgen.material.rule.BandlandsRule;
import net.minecraft.world.level.levelgen.material.rule.BlockRule;
import net.minecraft.world.level.levelgen.material.rule.ConditionRule;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.OreVeinRule;
import net.minecraft.world.level.levelgen.material.rule.SequenceRule;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Finds out from which height on a new chunk is only air, without working out its blocks.
 *
 * <p>The game's overworld is min(squeeze(upscale(slide(caves))), noodles) + buildings, and caves is min(land, entrances) wherever the land isn't thick. Above a height the
 * aquifer knows, nobody asks for more than "greater than 0 or not". If the land is 0 or less at all corners of the cells there, all that follows stays 0 or less: sliding goes
 * towards a number below 0, upscaling has no weights below 0, squeezing keeps the sign, a minimum only goes down, and buildings are looked at on their own. So neither the
 * noodles nor the entrances have to be asked.
 *
 * <p>Only for functions built exactly like that, everything else is left to the game.
 */
public final class OpenSky {
   /** What fills the sky. Not air: the lakes and seas of the world still have to be asked, as for every block that isn't solid. */
   public static final float OPEN = -1.0F;
   private static final OpenSky NONE = new OpenSky(null, 0, 0, 0, 0.0F);
   /** By the function itself, not by what it says. The functions belong to a world and go with it. */
   private static final Map<DensityFunction, OpenSky> KNOWN = new MapMaker().weakKeys().makeMap();
   private static final Map<NoiseGeneratorSettings, Boolean> LOOKED_AT = new MapMaker().weakKeys().makeMap();
   private final @Nullable DensityFunction land;
   private final int cellSizeXz;
   private final int cellSizeY;
   private final int from;
   private final float least;

   private OpenSky(@Nullable DensityFunction land, int cellSizeXz, int cellSizeY, int from, float least) {
      this.land = land;
      this.cellSizeXz = cellSizeXz;
      this.cellSizeY = cellSizeY;
      this.from = from;
      this.least = least;
   }

   /** Has to be called before {@link #of}. */
   public static void lookAt(NoiseGeneratorSettings settings) {
      if (!LOOKED_AT.containsKey(settings)) {
         DensityFunction all = settings.noiseRouter().finalDensity();
         OpenSky sky = find(all);
         if (sky == null || !readsNothingOf(all, settings)) {
            sky = NONE;
         }

         // Two worlds that share the function and not the rest: only if both allow it.
         KNOWN.merge(all, sky, (before, now) -> before == NONE ? before : now);
         LOOKED_AT.put(settings, true);
      }
   }

   public static @Nullable OpenSky of(DensityFunction finalDensity) {
      OpenSky sky = KNOWN.get(finalDensity);
      return sky == NONE ? null : sky;
   }

   private static DensityFunction open(DensityFunction function) {
      while (function instanceof HolderHolder named) {
         function = named.function().value();
      }

      return function;
   }

   private static @Nullable OpenSky find(DensityFunction all) {
      if (!(open(all) instanceof BinaryFunction(BinaryFunction.Type add, DensityFunction ground, DensityFunction buildings))
         || add != BinaryFunction.Type.ADD
         || open(buildings) != SimpleDensityFunction.BEARDIFIER
         || !(open(ground) instanceof BinaryFunction(BinaryFunction.Type min, DensityFunction squeezed, DensityFunction noodles))
         || min != BinaryFunction.Type.MIN
         || !(open(squeezed) instanceof UnaryFunction(UnaryFunction.Type squeeze, DensityFunction blocks))
         || squeeze != UnaryFunction.Type.SQUEEZE
         || !(open(blocks) instanceof UpscaleFunction(DensityFunction cells, UpscaleFunction.Axis x, UpscaleFunction.Axis y, UpscaleFunction.Axis z))
         || x.mode() != UpscaleFunction.Mode.INTERPOLATE_LINEAR
         || !x.equals(z)
         || y.mode() != UpscaleFunction.Mode.INTERPOLATE_LINEAR
         || !(open(cells) instanceof BinaryFunction(BinaryFunction.Type mul, DensityFunction blended, DensityFunction times))
         || mul != BinaryFunction.Type.MUL
         || !(open(times) instanceof ConstantFunction(float factor))
         || !(factor > 0.0F)
         || !(open(blended) instanceof BlendDensityFunction(DensityFunction slid))) {
         return null;
      }

      // Towards the bottom of the world, and before that towards its top.
      if (!(open(slid) instanceof LerpFunction(DensityFunction nearBottom, DensityFunction atBottom, DensityFunction slidAtTop))
         || !(open(atBottom) instanceof ConstantFunction)
         || !(open(slidAtTop) instanceof LerpFunction(DensityFunction nearTop, DensityFunction atTop, DensityFunction caves))
         || !(open(atTop) instanceof ConstantFunction(float top))
         || !(top <= 0.0F)
         || !(open(caves) instanceof RangeChoiceFunction choice)
         || !(open(choice.whenInRange()) instanceof BinaryFunction(BinaryFunction.Type cut, DensityFunction land, DensityFunction entrances))
         || cut != BinaryFunction.Type.MIN
         || !(choice.maxExclusive() > 0.0F)
         || !choice.input().equals(land)) {
         return null;
      }

      int[] bottom = heights(nearBottom, 0.0F, 1.0F);
      return bottom == null || heights(nearTop, 1.0F, 0.0F) == null ? null : new OpenSky(land, x.cellSize(), y.cellSize(), bottom[1], choice.minInclusive());
   }

   /** Between which heights this goes from one number to the other, or null if it isn't such a function or if rounding could leave the way between 0 and 1. */
   private static int @Nullable [] heights(DensityFunction function, float from, float to) {
      if (open(function) instanceof GradientFunction slide
         && slide.axis() == Axis.Y
         && slide.tiling() == TilingMode.CLAMP_TO_EDGE
         && slide.fromValue() == from
         && slide.toValue() == to
         && slide.fromCoordinate() instanceof GradientFunction.Coordinate.Absolute(int low)
         && slide.toCoordinate() instanceof GradientFunction.Coordinate.Absolute(int high)
         && low < high
         && from + (high - low) * ((to - from) / (high - low)) == to) {
         return new int[]{low, high};
      }

      return null;
   }

   /**
    * The game keeps what it worked out for a chunk, and who asks for a single place later may get it from there. With a shorter chunk it is worked out again, in another order,
    * and the last bit could differ. The game's own rules never ask for one of these functions, but a data pack may.
    */
   private static boolean readsNothingOf(DensityFunction all, NoiseGeneratorSettings settings) {
      Set<DensityFunction> kept = new HashSet<>();
      collect(all, kept);
      Set<DensityFunction> others = new HashSet<>();
      NoiseRouter router = settings.noiseRouter();
      collect(router.temperature(), others);
      collect(router.vegetation(), others);
      collect(router.continents(), others);
      collect(router.erosion(), others);
      collect(router.depth(), others);
      collect(router.ridges(), others);
      collect(router.chunkSurfaceLevel(), others);
      if (settings.aquifers().isPresent()) {
         Aquifer.Config water = settings.aquifers().get();
         collect(water.barrierNoise(), others);
         collect(water.fluidLevelFloodednessNoise(), others);
         collect(water.fluidLevelSpreadNoise(), others);
         collect(water.lavaNoise(), others);
         collect(water.exclusion(), others);
         collect(water.surfaceLevel(), others);
      }

      return collect(settings.materialRule().value(), others) && Collections.disjoint(kept, others);
   }

   /** The rules of the ground. False for one of another mod, nobody knows what it asks. */
   private static boolean collect(MaterialRule rule, Set<DensityFunction> kept) {
      switch (rule) {
         case MaterialRule.HolderHolder named -> {
            return collect(named.holder().value(), kept);
         }
         case ConditionRule when -> {
            return when.ifTrue().getClass().getName().startsWith("net.minecraft.") && collect(when.thenRun(), kept);
         }
         case SequenceRule several -> {
            for (MaterialRule one : several.sequence()) {
               if (!collect(one, kept)) {
                  return false;
               }
            }

            return true;
         }
         case OreVeinRule vein -> {
            collect(vein.density(), kept);
            collect(vein.richness(), kept);
            collect(vein.fillerGap(), kept);
            return true;
         }
         default -> {
            return rule instanceof BlockRule || rule instanceof BandlandsRule;
         }
      }
   }

   /** All that is kept for a chunk and changes with the height. */
   private static void collect(DensityFunction function, Set<DensityFunction> kept) {
      Set<DensityFunction> seen = Collections.newSetFromMap(new IdentityHashMap<>());
      new DfRewriteRule() {
         @Override
         public DensityFunction rewrite(DensityFunction one) {
            if (seen.add(one)) {
               if (one instanceof HolderHolder named) {
                  this.rewrite(named.function().value());
               } else {
                  if (one instanceof CacheFunction cache && (cache.domainAxes() & DensityFunction.AXIS_Y) != 0) {
                     kept.add(cache.input());
                  }

                  one.rewriteChildren(this);
               }
            }

            return one;
         }
      }.rewrite(function);
   }

   /** The volume without the sky, or null if there is none or if this chunk has to go the game's way. Above it no block is solid. */
   public @Nullable DensityVolume below(DensityVolume volume, SamplerContext context, DensitySamplerSet samplers, int onlySolidAbove) {
      int height = this.cellSizeY;
      if (volume.stepBlockX() != 1
         || volume.stepBlockY() != 1
         || volume.stepBlockZ() != 1
         || !fits(volume.minBlockX(), volume.sizeX(), this.cellSizeXz)
         || !fits(volume.minBlockY(), volume.sizeY(), height)
         || !fits(volume.minBlockZ(), volume.sizeZ(), this.cellSizeXz)) {
         return null;
      }

      Blender old = context.getField(Blender.CONTEXT_KEY);
      Beardifier buildings = context.getField(Beardifier.CONTEXT_KEY);
      if (old != null && !old.isEmpty() || buildings != null && buildings.getClass() != Beardifier.class) {
         return null;
      }

      int bottom = Math.max(Math.max(onlySolidAbove + 1, this.from), volume.minBlockY());
      BoundingBox reach = buildings == null ? null : ((ReachOfBuildings)buildings).uranium$affectedBox();
      if (reach != null) {
         bottom = Math.max(bottom, reach.maxY() + 1);
      }

      bottom = Math.ceilDiv(bottom, height) * height;
      int top = volume.minBlockY() + volume.sizeY();
      if (bottom <= volume.minBlockY() || bottom + height > top) {
         return null;
      }

      // The corners of all cells in the sky, those on its lower and upper edge too. The game asks for the same ones.
      DensityVolume corners = new DensityVolume(
         volume.sizeX() / this.cellSizeXz + 1,
         (top - bottom) / height + 1,
         volume.sizeZ() / this.cellSizeXz + 1,
         volume.minBlockX(),
         bottom,
         volume.minBlockZ(),
         this.cellSizeXz,
         height,
         this.cellSizeXz
      );
      int solid = -1;

      try (ScopedDensityBuffer buffer = samplers.get(this.land).sampleVolume(corners)) {
         float[] land = buffer.asArrayUnsafe();
         int rows = corners.sizeY();

         for (int column = 0; column < corners.size(); column += rows) {
            for (int row = rows - 1; row > solid; row--) {
               if (!(land[column + row] <= 0.0F && land[column + row] >= this.least)) {
                  solid = row;
               }
            }
         }
      }

      // A cell reaches up to the next corner, so above the highest corner that isn't open one more row is left to the game.
      bottom += (solid + 1) * height;
      return bottom + height > top
         ? null
         : new DensityVolume(volume.sizeX(), bottom - volume.minBlockY(), volume.sizeZ(), volume.minBlockX(), volume.minBlockY(), volume.minBlockZ());
   }

   private static boolean fits(int from, int size, int cell) {
      return Math.floorMod(from, cell) == 0 && size % cell == 0;
   }

   /** Puts the lower part into the whole chunk and opens the sky above it. */
   public static void fill(float[] all, DensityVolume volume, float[] lower, DensityVolume below) {
      int height = volume.sizeY();
      int known = below.sizeY();

      for (int column = 0; column < volume.sizeX() * volume.sizeZ(); column++) {
         System.arraycopy(lower, column * known, all, column * height, known);
         java.util.Arrays.fill(all, column * height + known, (column + 1) * height, OPEN);
      }
   }
}
