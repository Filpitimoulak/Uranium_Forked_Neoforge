package dev.uranium.distant;

import dev.uranium.mixin.UraniumMixinPlugin;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.AzaleaBlock;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusFlowerBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FlowerBedBlock;
import net.minecraft.world.level.block.LeafLitterBlock;
import net.minecraft.world.level.block.LilyPadBlock;
import net.minecraft.world.level.block.NetherSproutsBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.SeagrassBlock;
import net.minecraft.world.level.block.SmallDripleafBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.TallSeagrassBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BambooLeaves;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.Nullable;

/**
 * Small plants in their real shape: grass, ferns, flowers and dead bushes as two crossed faces, bamboo as a thin stalk with leaves. Only pieces of the finest
 * level that are close, or in the middle of a zoom, are made with them (LandTile.planted). Each plant comes from the game's own random numbers for its chunk,
 * so most of them stand where the real one does.
 */
public final class Sprouts {
   public static final boolean ON = UraniumMixinPlugin.states().isOn("distant.plants");
   /** How the shader draws a paint: two crossed faces from corner to corner, a stalk with four sides, or two faces along the axes, as the leaves of bamboo. */
   public static final int CROSS = 1;
   public static final int STALK = 2;
   public static final int LEAVES = 3;

   /** Bamboo grows no higher than this in the game: up to 16 blocks of stalk, and its tip on them. */
   static final int TALLEST_BAMBOO = 17;

   private Sprouts() {
   }

   /** One of the three above, or 0 for all other blocks. */
   public static int shape(BlockState block) {
      if (block.getBlock() instanceof BambooStalkBlock) {
         return block.getValue(BambooStalkBlock.LEAVES) == BambooLeaves.NONE ? STALK : LEAVES;
      }

      return switch (block.getBlock()) {
         case FlowerBedBlock b -> 0;
         case LeafLitterBlock b -> 0;
         case LilyPadBlock b -> 0;
         case CropBlock b -> 0;
         case StemBlock b -> 0;
         case AttachedStemBlock b -> 0;
         case SeaPickleBlock b -> 0;
         case SeagrassBlock b -> 0;
         case TallSeagrassBlock b -> 0;
         case NetherWartBlock b -> 0;
         case NetherSproutsBlock b -> 0;
         case PitcherCropBlock b -> 0;
         case SmallDripleafBlock b -> 0;
         case AzaleaBlock b -> 0;
         case CactusFlowerBlock b -> 0;
         case VegetationBlock b -> CROSS;
         default -> 0;
      };
   }

   static boolean is(BlockState block) {
      return shape(block) != 0;
   }

   static boolean isBamboo(@Nullable BlockState block) {
      return block != null && block.getBlock() instanceof BambooStalkBlock;
   }

   /** The plant that a player saw stands here instead of the one from the seed. */
   static void plantSeen(LandTile tile, int x, int z, int foot, int top, BlockState highest) {
      LandBlocks blocks = tile.blocks;
      int kept = 0;

      for (int i = 0; i < blocks.hangingCount; i++) {
         int entry = blocks.hanging[i];
         if (entry >>> 22 != (x << 5 | z) || !isBamboo(blocks.kind(entry & LandBlocks.KIND_MASK))) {
            blocks.hanging[kept++] = entry;
         }
      }

      blocks.hangingCount = kept;

      for (int y = foot + 1; y <= top; y++) {
         BlockState block = seen(highest, top - y);
         if (tile.planted || !LandPlants.isLarge(block)) {
            blocks.hang(x, z, y, block);
         } else {
            blocks.putMiddle(blocks.index(x, z), y, block);
         }
      }
   }

   /** Explored land only knows the highest block. Below large leaves the game has a second one with them, then small ones, then the bare stalk. */
   private static BlockState seen(BlockState highest, int depth) {
      if (depth == 0) {
         return highest;
      }

      boolean isGrown = highest.getValue(BambooStalkBlock.LEAVES) == BambooLeaves.LARGE;
      return highest.setValue(BambooStalkBlock.LEAVES, isGrown && depth == 1 ? BambooLeaves.LARGE : isGrown && depth == 2 ? BambooLeaves.SMALL : BambooLeaves.NONE);
   }

   /** Adds the plants of one column, from entry i of LandBlocks.hanging on. Gives the first entry that is something else. */
   static int add(LandTile tile, LandBlocks blocks, LandColors colors, LandQuads.Builder quads, int i) {
      int first = blocks.hanging[i];
      int x = first >>> 27;
      int z = first >>> 22 & 31;
      int bottom = blocks.hangingY(first);
      int end = i + 1;

      while (end < blocks.hangingCount && blocks.hanging[end] >>> LandBlocks.KIND_BITS == (first >>> LandBlocks.KIND_BITS) + end - i && is(blocks.kind(blocks.hanging[end] & LandBlocks.KIND_MASK))) {
         end++;
      }

      int column = blocks.index(x, z);
      int place = LandTile.index(x, z);
      if (!stands(tile, place, bottom) || blocks.isBody(column, bottom)) {
         return end;
      }

      // Where a player was, bamboo would have been seen: it is the highest block of its column.
      boolean isGone = tile.seen[place] && (tile.canes == null || !tile.canes.get(place));

      for (int at = i; at < end; at++) {
         BlockState block = blocks.kind(blocks.hanging[at] & LandBlocks.KIND_MASK);
         int y = bottom + at - i;
         if (isBamboo(block)) {
            if (isGone) {
               continue;
            }

            if (at == i || !isBamboo(blocks.kind(blocks.hanging[at - 1] & LandBlocks.KIND_MASK))) {
               int top = at + 1;

               while (top < end && isBamboo(blocks.kind(blocks.hanging[top] & LandBlocks.KIND_MASK))) {
                  top++;
               }

               add(tile, blocks, colors, quads, x, z, y, y + top - at, block.setValue(BambooStalkBlock.LEAVES, BambooLeaves.NONE));
            }

            // In a piece without small plants the leaves are whole blocks already.
            if (shape(block) == LEAVES && tile.planted) {
               add(tile, blocks, colors, quads, x, z, y, y + 1, block);
            }
         } else {
            add(tile, blocks, colors, quads, x, z, y, y + 1, block);
         }
      }

      return end;
   }

   /** Remembered land knows nothing of its plants. They are only put where its ground is still as the seed made it. */
   private static boolean stands(LandTile tile, int place, int bottom) {
      return !tile.seen[place] || tile.canes != null && tile.canes.get(place) || tile.madeTop != null && tile.ground[place] == bottom - 1 && tile.madeTop[place] == tile.top[place] && tile.water[place] == LandTile.NONE;
   }

   private static void addHead(LandTile tile, LandColors colors, LandQuads.Builder quads, int x, int z, int bottom, BlockState block, boolean front, int shade) {
      int color = colors.head(block, front, tile.biome[LandTile.index(x, z)], tile.blockX(x), tile.blockZ(z));
      if (color >= 0) {
         quads.sprouts++;
         quads.add(LandQuads.UP, LandQuads.hanging(front ? LandQuads.EAST : LandQuads.WEST, x, z, bottom + 1, bottom, color, false, shade), bottom, bottom + 1);
      }
   }

   private static void add(LandTile tile, LandBlocks blocks, LandColors colors, LandQuads.Builder quads, int x, int z, int bottom, int top, BlockState block) {
      int color = colors.hanging(block, tile.biome[LandTile.index(x, z)], tile.blockX(x), tile.blockZ(z));
      if (color >= 0) {
         int shade = blocks.shade(blocks.index(x, z), bottom + top >> 1);
         quads.hasHangings = true;
         quads.sprouts += 4;

         for (Direction side : Direction.Plane.HORIZONTAL) {
            // They look to all sides, so they are with the group that is almost always drawn.
            quads.add(LandQuads.UP, LandQuads.hanging(Hangings.group(side), x, z, top, bottom, color, false, shade), bottom, top);
         }

         if (block.is(Blocks.SUNFLOWER) && block.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER) {
            addHead(tile, colors, quads, x, z, bottom, block, true, shade);
            addHead(tile, colors, quads, x, z, bottom, block, false, shade);
         }
      }
   }
}
