package dev.uranium.generation.surface;

import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.condition.AbovePreliminarySurfaceCondition;
import net.minecraft.world.level.levelgen.material.condition.BiomeCondition;
import net.minecraft.world.level.levelgen.material.condition.ConditionEvaluator;
import net.minecraft.world.level.levelgen.material.condition.HoleCondition;
import net.minecraft.world.level.levelgen.material.condition.MaterialCondition;
import net.minecraft.world.level.levelgen.material.condition.NoiseThresholdCondition;
import net.minecraft.world.level.levelgen.material.condition.NotCondition;
import net.minecraft.world.level.levelgen.material.condition.SteepCondition;
import net.minecraft.world.level.levelgen.material.condition.StoneDepthCondition;
import net.minecraft.world.level.levelgen.material.condition.VerticalGradientCondition;
import net.minecraft.world.level.levelgen.material.condition.WaterCondition;
import net.minecraft.world.level.levelgen.material.condition.YCondition;
import net.minecraft.world.level.levelgen.material.condition.MaterialCondition.HolderHolder;
import net.minecraft.world.level.levelgen.placement.CaveSurface;
import org.jspecify.annotations.Nullable;

abstract class SurfaceCondition {
   static final SurfaceCondition ALWAYS = new SurfaceCondition.Fixed(true);
   static final SurfaceCondition NEVER = new SurfaceCondition.Fixed(false);

   abstract boolean holds(Spot var1);

   static SurfaceCondition of(MaterialCondition condition, Spot spot) {
      MaterialRuleContext context = spot.context;

      return switch (condition) {
         case HolderHolder(Holder<MaterialCondition> holder) -> of(holder.value(), spot);
         case NotCondition(MaterialCondition target) -> not(of(target, spot));
         case BiomeCondition(HolderSet<Biome> biomes) -> biome(biomes, context.possibleBiomes());
         case StoneDepthCondition depth -> new SurfaceCondition.Depth(depth);
         case WaterCondition water -> new SurfaceCondition.Water(water);
         case YCondition height -> new SurfaceCondition.Height(context.resolveAnchorY(height.anchor()), height.surfaceDepthMultiplier(), height.addStoneDepth());
         case VerticalGradientCondition gradient -> new SurfaceCondition.Gradient(
            context.resolveAnchorY(gradient.trueAtAndBelow()), context.resolveAnchorY(gradient.falseAtAndAbove()), gradient.compile(context)
         );
         case AbovePreliminarySurfaceCondition above -> new SurfaceCondition.NearSurface();
         case NoiseThresholdCondition noise when !noise.is3d() -> new SurfaceCondition.OnceAColumn(noise.compile(context));
         case SteepCondition steep -> new SurfaceCondition.OnceAColumn(steep.compile(context));
         case HoleCondition hole -> new SurfaceCondition.OnceAColumn(hole.compile(context));
         default -> new SurfaceCondition.EachBlock(condition.compile(context));
      };
   }

   private static SurfaceCondition not(SurfaceCondition condition) {
      return condition == ALWAYS ? NEVER : (condition == NEVER ? ALWAYS : new SurfaceCondition.Not(condition));
   }

   private static SurfaceCondition biome(HolderSet<Biome> biomes, @Nullable Set<Holder<Biome>> possible) {
      if (possible != null) {
         boolean any = false;

         for (Holder<Biome> biome : biomes) {
            any |= possible.contains(biome);
         }

         if (!any) {
            return NEVER;
         }

         boolean all = true;

         for (Holder<Biome> biome : possible) {
            all &= biomes.contains(biome);
         }

         if (all) {
            return ALWAYS;
         }
      }

      return new SurfaceCondition.InBiome(biomes);
   }

   private static boolean atLeast(Spot spot, int height, boolean fromTheTop) {
      if (fromTheTop) {
         return spot.y + spot.groundAbove >= height;
      }

      boolean holds = spot.y >= height;
      if (holds) {
         spot.sameDownTo(height);
      }

      return holds;
   }

   private static final class Depth extends SurfaceCondition {
      private final StoneDepthCondition game;
      private final boolean ceiling;
      private int column = -1;
      private int deepest;

      Depth(StoneDepthCondition game) {
         this.game = game;
         this.ceiling = game.surfaceType() == CaveSurface.CEILING;
      }

      @Override
      boolean holds(Spot spot) {
         if (this.column != spot.column) {
            this.column = spot.column;
            int surfaceDepth = this.game.addSurfaceDepth() ? spot.context.surfaceDepth() : 0;
            int secondaryDepth = this.game.secondaryDepthRange() == 0
               ? 0
               : (int)Mth.map(spot.context.getSurfaceSecondary(), -1.0, 1.0, 0.0, this.game.secondaryDepthRange());
            this.deepest = 1 + this.game.offset() + surfaceDepth + secondaryDepth;
         }

         if (this.ceiling) {
            boolean holds = spot.groundBelow <= this.deepest;
            if (!holds) {
               spot.sameDownTo((int)Math.max(Integer.MIN_VALUE, spot.y - ((long)spot.groundBelow - this.deepest) + 1L));
            }

            return holds;
         } else {
            boolean holds = spot.groundAbove <= this.deepest;
            if (holds) {
               spot.sameDownTo((int)Math.max(Integer.MIN_VALUE, spot.y - ((long)this.deepest - spot.groundAbove)));
            }

            return holds;
         }
      }
   }

   private static final class EachBlock extends SurfaceCondition {
      private final ConditionEvaluator game;

      EachBlock(ConditionEvaluator game) {
         this.game = game;
      }

      @Override
      boolean holds(Spot spot) {
         spot.sameDownTo(spot.y);
         return this.game.test();
      }
   }

   private static final class Fixed extends SurfaceCondition {
      private final boolean holds;

      Fixed(boolean holds) {
         this.holds = holds;
      }

      @Override
      boolean holds(Spot spot) {
         return this.holds;
      }
   }

   private static final class Gradient extends SurfaceCondition {
      private final int always;
      private final int never;
      private final ConditionEvaluator game;

      Gradient(int always, int never, ConditionEvaluator game) {
         this.always = always;
         this.never = never;
         this.game = game;
      }

      @Override
      boolean holds(Spot spot) {
         if (spot.y <= this.always) {
            return true;
         } else if (spot.y >= this.never) {
            spot.sameDownTo(Math.max(this.never, this.always + 1));
            return false;
         } else {
            spot.sameDownTo(spot.y);
            return this.game.test();
         }
      }
   }

   private static final class Height extends SurfaceCondition {
      private final int height;
      private final int surfaceDepthMultiplier;
      private final boolean fromTheTop;

      Height(int height, int surfaceDepthMultiplier, boolean fromTheTop) {
         this.height = height;
         this.surfaceDepthMultiplier = surfaceDepthMultiplier;
         this.fromTheTop = fromTheTop;
      }

      @Override
      boolean holds(Spot spot) {
         return SurfaceCondition.atLeast(spot, this.height + spot.context.surfaceDepth() * this.surfaceDepthMultiplier, this.fromTheTop);
      }
   }

   private static final class InBiome extends SurfaceCondition {
      private final HolderSet<Biome> biomes;
      private @Nullable Holder<Biome> last;
      private boolean holds;

      InBiome(HolderSet<Biome> biomes) {
         this.biomes = biomes;
      }

      @Override
      boolean holds(Spot spot) {
         Holder<Biome> biome = spot.biome();
         if (biome != this.last) {
            this.last = biome;
            this.holds = this.biomes.contains(biome);
         }

         return this.holds;
      }
   }

   private static final class NearSurface extends SurfaceCondition {
      @Override
      boolean holds(Spot spot) {
         return SurfaceCondition.atLeast(spot, spot.context.getMinSurfaceLevel(), false);
      }
   }

   private static final class Not extends SurfaceCondition {
      private final SurfaceCondition target;

      Not(SurfaceCondition target) {
         this.target = target;
      }

      @Override
      boolean holds(Spot spot) {
         return !this.target.holds(spot);
      }
   }

   private static final class OnceAColumn extends SurfaceCondition {
      private final ConditionEvaluator game;
      private int column = -1;
      private boolean holds;

      OnceAColumn(ConditionEvaluator game) {
         this.game = game;
      }

      @Override
      boolean holds(Spot spot) {
         if (this.column != spot.column) {
            this.column = spot.column;
            this.holds = this.game.test();
         }

         return this.holds;
      }
   }

   private static final class Water extends SurfaceCondition {
      private final WaterCondition game;

      Water(WaterCondition game) {
         this.game = game;
      }

      @Override
      boolean holds(Spot spot) {
         return spot.water == Integer.MIN_VALUE
            ? true
            : SurfaceCondition.atLeast(
               spot, spot.water + this.game.offset() + spot.context.surfaceDepth() * this.game.surfaceDepthMultiplier(), this.game.addStoneDepth()
            );
      }
   }
}
