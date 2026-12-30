package dev.uranium.generation.surface;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext.PrefillableDensityGetter;
import net.minecraft.world.level.levelgen.material.condition.MaterialCondition;
import net.minecraft.world.level.levelgen.material.rule.BlockRule;
import net.minecraft.world.level.levelgen.material.rule.ConditionRule;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.OreVeinRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;
import net.minecraft.world.level.levelgen.material.rule.SequenceRule;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule.HolderHolder;
import org.jspecify.annotations.Nullable;

abstract class SurfaceRule {
   private static final SurfaceRule NOTHING = new SurfaceRule.Always(null);

   abstract @Nullable BlockState block(Spot var1);

   static SurfaceRule of(MaterialRule rule, Spot spot) {
      return switch (rule) {
         case HolderHolder(Holder<MaterialRule> holder) -> of(holder.value(), spot);
         case BlockRule(BlockState block) -> new SurfaceRule.Always(block);
         case ConditionRule(MaterialCondition condition, MaterialRule then) -> when(SurfaceCondition.of(condition, spot), then, spot);
         case SequenceRule(List<MaterialRule> rules) -> firstOf(rules, spot);
         case OreVeinRule vein -> SurfaceRule.OreVein.of(vein, spot.context);
         default -> new SurfaceRule.EachBlock(rule.compile(spot.context));
      };
   }

   private static SurfaceRule when(SurfaceCondition condition, MaterialRule then, Spot spot) {
      if (condition == SurfaceCondition.NEVER) {
         return NOTHING;
      }

      SurfaceRule rule = of(then, spot);
      return rule != NOTHING && condition != SurfaceCondition.ALWAYS ? new SurfaceRule.When(condition, rule) : rule;
   }

   private static SurfaceRule firstOf(List<MaterialRule> rules, Spot spot) {
      List<SurfaceRule> left = new ArrayList<>();

      for (MaterialRule rule : rules) {
         SurfaceRule next = of(rule, spot);
         if (next instanceof SurfaceRule.FirstOf inner) {
            left.addAll(List.of(inner.rules));
         } else if (next != NOTHING) {
            left.add(next);
         }

         if (!left.isEmpty() && left.getLast() instanceof SurfaceRule.Always) {
            break;
         }
      }

      return left.isEmpty() ? NOTHING : (left.size() == 1 ? left.getFirst() : new SurfaceRule.FirstOf(left.toArray(SurfaceRule[]::new)));
   }

   private static final class Always extends SurfaceRule {
      private final @Nullable BlockState block;

      Always(@Nullable BlockState block) {
         this.block = block;
      }

      @Override
      @Nullable BlockState block(Spot spot) {
         return this.block;
      }
   }

   private static final class EachBlock extends SurfaceRule {
      private final RuleEvaluator game;

      EachBlock(RuleEvaluator game) {
         this.game = game;
      }

      @Override
      @Nullable BlockState block(Spot spot) {
         spot.sameDownTo(spot.y);
         return this.game.tryApply(spot.context.blockX(), spot.y, spot.context.blockZ());
      }
   }

   private static final class FirstOf extends SurfaceRule {
      private final SurfaceRule[] rules;

      FirstOf(SurfaceRule[] rules) {
         this.rules = rules;
      }

      @Override
      @Nullable BlockState block(Spot spot) {
         for (SurfaceRule rule : this.rules) {
            BlockState block = rule.block(spot);
            if (block != null) {
               return block;
            }
         }

         return null;
      }
   }

   private static final class OreVein extends SurfaceRule {
      private final RuleEvaluator game;
      private final float[] density;
      private final DensityVolume volume;
      private int column = -1;
      private int outsideFrom;
      private int outsideTo;

      private OreVein(RuleEvaluator game, float[] density, DensityVolume volume) {
         this.game = game;
         this.density = density;
         this.volume = volume;
      }

      static SurfaceRule of(OreVeinRule vein, MaterialRuleContext context) {
         RuleEvaluator game = vein.compile(context);
         if (context.getDensitiesInChunk(vein.density(), true) instanceof PrefillableDensityGetter filled) {
            DensityBuffer buffer = filled.prefillBuffer;
            DensityVolume volume = filled.prefillVolume;
            if (buffer != null && volume.sizeY() > 1 && volume.stepBlockY() == 1) {
               return new SurfaceRule.OreVein(game, buffer.asArrayUnsafe(), volume);
            }
         }

         return new SurfaceRule.EachBlock(game);
      }

      @Override
      @Nullable BlockState block(Spot spot) {
         if (this.column != spot.column || spot.y > this.outsideFrom || spot.y < this.outsideTo) {
            int index = this.volume.indexOfBlock(spot.context.blockX(), spot.y, spot.context.blockZ());
            if (index < 0 || !(this.density[index] <= 0.0F)) {
               spot.sameDownTo(spot.y);
               return this.game.tryApply(spot.context.blockX(), spot.y, spot.context.blockZ());
            }

            int y;
            for (y = spot.y; y > this.volume.minBlockY() && this.density[index - 1] <= 0.0F; y--) {
               index--;
            }

            this.column = spot.column;
            this.outsideFrom = spot.y;
            this.outsideTo = y;
         }

         spot.sameDownTo(this.outsideTo);
         return null;
      }
   }

   private static final class When extends SurfaceRule {
      private final SurfaceCondition condition;
      private final SurfaceRule then;

      When(SurfaceCondition condition, SurfaceRule then) {
         this.condition = condition;
         this.then = then;
      }

      @Override
      @Nullable BlockState block(Spot spot) {
         return this.condition.holds(spot) ? this.then.block(spot) : null;
      }
   }
}
