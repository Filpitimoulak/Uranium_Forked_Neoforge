package dev.uranium.distant;

import dev.uranium.mixin.UraniumMixinPlugin;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.HangingMossBlock;
import net.minecraft.world.level.block.HangingRootsBlock;
import net.minecraft.world.level.block.MangrovePropaguleBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What hangs on trees and has no body: vines as flat faces, moss, roots and seedlings as two crossed ones, as in the game. Only on the finest level, only
 * pieces in the picture of a zoom are made with them (LandTile.hung), and only as near as small plants. Without a zoom no piece has any.
 */
public final class Hangings {
   public static final boolean ON = UraniumMixinPlugin.states().isOn("distant.hangings");
   private static volatile boolean shown = true;
   private static final Direction[] SIDES = new Direction[]{Direction.NORTH, Direction.WEST, Direction.EAST, Direction.SOUTH};

   private Hangings() {
   }

   /** For Turns: whether pieces get them from now on. The lists of trees keep them. */
   public static void show(boolean show) {
      shown = show;
   }

   public static boolean isShown() {
      return ON && shown;
   }

   public static boolean is(BlockState block) {
      return block.getBlock() instanceof VineBlock || isCross(block);
   }

   public static boolean isCross(BlockState block) {
      return block.getBlock() instanceof HangingMossBlock || block.getBlock() instanceof HangingRootsBlock || block.getBlock() instanceof MangrovePropaguleBlock;
   }

   static int group(Direction side) {
      return switch (side) {
         case NORTH -> LandQuads.NORTH;
         case WEST -> LandQuads.WEST;
         case EAST -> LandQuads.EAST;
         default -> LandQuads.SOUTH;
      };
   }

   static void add(LandTile tile, LandBlocks blocks, LandColors colors, LandQuads.Builder quads) {
      for (int i = 0; i < blocks.hangingCount; ) {
         if (Sprouts.ON && Sprouts.is(blocks.kind(blocks.hanging[i] & LandBlocks.KIND_MASK))) {
            i = Sprouts.add(tile, blocks, colors, quads, i);
            continue;
         }

         int first = blocks.hanging[i++];
         int x = first >>> 27;
         int z = first >>> 22 & 31;
         int bottom = blocks.hangingY(first);
         int top = bottom + 1;

         // Harvest finds them from below, so a long vine lies here in one row.
         while (i < blocks.hangingCount && blocks.hanging[i] == first + (top - bottom << LandBlocks.KIND_BITS)) {
            i++;
            top++;
         }

         int column = blocks.index(x, z);
         int place = LandTile.index(x, z);
         if (!tile.seen[place] && !blocks.isBody(column, bottom)) {
            BlockState block = blocks.kind(first & LandBlocks.KIND_MASK);
            Holder<Biome> biome = tile.biome[place];
            boolean isCross = isCross(block);
            int color = colors.hanging(block, biome, tile.blockX(x), tile.blockZ(z));
            if (color >= 0) {
               int shade = blocks.shade(column, bottom + top >> 1);
               quads.hasHangings = true;

               for (Direction side : SIDES) {
                  if (isCross) {
                     // Each of the four can be seen from two sides of the piece, so they are with the group that is almost always drawn.
                     quads.add(LandQuads.UP, LandQuads.hanging(group(side), x, z, top, bottom, color, false, shade), bottom, top);
                  } else if (block.getValue(VineBlock.getPropertyForFace(side))) {
                     int front = group(side.getOpposite());
                     quads.add(front, LandQuads.hanging(front, x, z, top, bottom, color, true, shade), bottom, top);
                     if (!isBacked(blocks, blocks.index(x + side.getStepX(), z + side.getStepZ()), bottom, top)) {
                        quads.add(group(side), LandQuads.hanging(group(side), x, z, top, bottom, color, false, shade), bottom, top);
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean isBacked(LandBlocks blocks, int column, int bottom, int top) {
      for (int y = bottom; y < top; y++) {
         if (!blocks.isBody(column, y)) {
            return false;
         }
      }

      return true;
   }
}
