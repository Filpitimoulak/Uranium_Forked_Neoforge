package dev.uranium.generation.surface;

import java.util.function.Supplier;
import net.minecraft.core.SectionPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;
import org.jspecify.annotations.Nullable;

public final class SurfaceColumns {
   private static final int NEVER = Integer.MAX_VALUE;
   private final MaterialRuleContext context;
   private final Spot spot;
   private final SurfaceRule rule;
   private final MutableBlockPos pos = new MutableBlockPos();
   private final Caves caves = new Caves();

   public SurfaceColumns(MaterialRule rule, MaterialRuleContext context) {
      this.context = context;
      this.spot = new Spot(context);
      this.rule = SurfaceRule.of(rule, this.spot);
   }

   private @Nullable BlockState ask(int y, int groundAbove, int groundBelow, int water) {
      this.context.updateY(groundAbove, groundBelow, water, y);
      Spot spot = this.spot;
      spot.y = y;
      spot.groundAbove = groundAbove;
      spot.groundBelow = groundBelow;
      spot.water = water;
      spot.lowest = Integer.MIN_VALUE;
      return this.rule.block(spot);
   }

   public void fill(ChunkAccess chunk, NoiseColumn column, int blockX, int blockZ, @Nullable CarvingMask carved, Aquifer aquifer) {
      int x = SectionPos.sectionRelative(blockX);
      int z = SectionPos.sectionRelative(blockZ);
      LevelHeightAccessor height = chunk.getHeightAccessorForGeneration();
      int minY = Math.max(height.getMinY(), column.minBlockY());
      int maxY = height.getMaxY();
      MutableBlockPos pos = this.pos.set(blockX, 0, blockZ);
      this.context.updateXZ(blockX, blockZ, column.surfaceGradientX(), column.surfaceGradientZ());
      this.spot.column++;
      this.caves.startColumn(carved, x, z);
      int groundAbove = 0;
      int water = Integer.MIN_VALUE;
      int ceiling = Integer.MAX_VALUE;
      boolean carvedTop = false;
      BlockState answer = null;
      int answerDownTo = Integer.MAX_VALUE;
      int y = column.topIndexY();

      while (y >= 0) {
         int blockY = column.blockY(y);
         boolean inReach = blockY >= minY && blockY <= maxY;
         BlockState noise = column.getBlockForIndex(y);
         if (noise != NoiseColumn.SOLID) {
            answerDownTo = Integer.MAX_VALUE;
            if (noise == NoiseColumn.AIR) {
               groundAbove = 0;
               water = Integer.MIN_VALUE;
            } else {
               if (water == Integer.MIN_VALUE) {
                  water = blockY + 1;
               }

               if (inReach) {
                  set(chunk, x, blockY, blockY, z, noise);
                  if (column.scheduleFluidUpdateForIndex(y)) {
                     chunk.markPosForPostProcessing(pos.setY(blockY));
                  }
               }
            }

            carvedTop &= this.caves.isCarved(blockY);
            y--;
         } else {
            if (y <= ceiling) {
               ceiling = column.getCeilingBelowIndex(y);
            }

            groundAbove++;
            if (!inReach) {
               y--;
            } else {
               int groundBelow = y - ceiling + 1;
               if (blockY < answerDownTo) {
                  answer = this.ask(blockY, groundAbove, groundBelow, water);
                  answerDownTo = this.spot.lowest;
               }

               boolean inCave = this.caves.isCarved(blockY);
               if (!inCave && !carvedTop) {
                  int last = Math.max(Math.max(answerDownTo, minY), Math.max(blockY - groundBelow + 1, this.caves.nextBelow(blockY) + 1));
                  if (answer != null) {
                     set(chunk, x, blockY, last, z, answer);
                     if (!answer.getFluidState().isEmpty()) {
                        for (int wet = blockY; wet >= last; wet--) {
                           chunk.markPosForPostProcessing(pos.setY(wet));
                        }
                     }
                  }

                  groundAbove += blockY - last;
                  y -= blockY - last + 1;
               } else {
                  y--;
                  BlockState block = answer;
                  if (inCave && (block == null || !block.is(BlockTags.UNCARVABLE))) {
                     BlockState inside = aquifer.computeSubstance(blockX, blockY, blockZ, 0.0);
                     if (inside == NoiseColumn.AIR) {
                        carvedTop |= groundAbove == 1;
                        continue;
                     }

                     if (inside != NoiseColumn.SOLID) {
                        carvedTop |= groundAbove == 1;
                        set(chunk, x, blockY, blockY, z, inside);
                        if (aquifer.shouldScheduleFluidUpdate()) {
                           chunk.markPosForPostProcessing(pos.setY(blockY));
                        }
                        continue;
                     }
                  }

                  if (carvedTop) {
                     if (block != null && block.is(Blocks.DIRT)) {
                        block = this.ask(blockY, 1, groundBelow, water);
                     }

                     carvedTop = false;
                  }

                  if (block != null) {
                     set(chunk, x, blockY, blockY, z, block);
                     if (!block.getFluidState().isEmpty()) {
                        chunk.markPosForPostProcessing(pos.setY(blockY));
                     }
                  }
               }
            }
         }
      }
   }

   public static void finish(ChunkAccess chunk) {
      for (LevelChunkSection section : chunk.getSections()) {
         if (section instanceof FillableSection fillable) {
            fillable.uranium$finish();
         }
      }
   }

   private static void set(ChunkAccess chunk, int x, int top, int bottom, int z, BlockState block) {
      int y = top;

      while (y >= bottom) {
         int last = Math.max(bottom, y & -16);
         LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
         if (last < y && section instanceof FillableSection fillable) {
            fillable.uranium$fill(x, y & 15, last & 15, z, block);
         } else {
            for (int i = y; i >= last; i--) {
               section.setBlockState(x, i & 15, z, block, false);
            }
         }

         y = last - 1;
      }
   }

   public static final class Later implements RuleEvaluator {
      private final Supplier<RuleEvaluator> maker;
      private @Nullable RuleEvaluator rules;

      public Later(Supplier<RuleEvaluator> maker) {
         this.maker = maker;
      }

      @Override
      public @Nullable BlockState tryApply(int blockX, int blockY, int blockZ) {
         if (this.rules == null) {
            this.rules = this.maker.get();
         }

         return this.rules.tryApply(blockX, blockY, blockZ);
      }
   }
}
