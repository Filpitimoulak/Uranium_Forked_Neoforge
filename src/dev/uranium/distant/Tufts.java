package dev.uranium.distant;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.SimpleBlockFeature;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.feature.stateproviders.SimpleStateProvider;
import net.minecraft.world.level.levelgen.feature.stateproviders.WeightedStateProvider;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.NoiseThresholdCountPlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;

public final class Tufts {
   private static final float HITS = 0.25F;
   private static final int COLUMNS = 256;

   private Tufts() {
   }

   public static float share(BiomeGenerationSettings settings) {
      float tries = 0.0F;

      for (HolderSet<PlacedFeature> step : settings.features()) {
         for (Holder<PlacedFeature> holder : step) {
            PlacedFeature placed = holder.value();
            if (isGrass(placed.feature().value())) {
               tries += tries(placed.placement());
            }
         }
      }

      return 1.0F - (float)Math.exp(-tries * 0.25F / 256.0F);
   }

   private static boolean isGrass(Feature feature) {
      if (feature instanceof SimpleBlockFeature simple) {
         switch ((BlockStateProvider)simple.toPlace().value()) {
            case SimpleStateProvider one:
               if (isGrass(one.state())) {
                  return true;
               }
               break;
            case WeightedStateProvider some:
               if (some.weightedList().unwrap().stream().allMatch(entry -> isGrass(entry.value()))) {
                  return true;
               }
               break;
            default:
         }
      }

      return false;
   }

   private static boolean isGrass(BlockState block) {
      return block.is(Blocks.SHORT_GRASS) || block.is(Blocks.FERN);
   }

   private static float tries(List<PlacementModifier> placement) {
      float tries = 1.0F;

      for (PlacementModifier modifier : placement) {
         tries *= switch (modifier) {
            case CountPlacement count -> (count.count().minInclusive() + count.count().maxInclusive()) / 2.0F;
            case NoiseThresholdCountPlacement count -> count.aboveNoise();
            default -> 1.0F;
         };
      }

      return tries;
   }
}
