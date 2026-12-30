package dev.uranium.distant;

import dev.uranium.mixin.UraniumMixinPlugin;
import java.util.Arrays;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Where the ground of each column begins and ends, in worlds without a floor: islands with nothing below them, and islands above each other. A column of far land
 * otherwise only knows its highest block, and its walls would go down from there to whatever stands beside it, like a pillar in the air.
 */
public final class Islands {
   /** So many above each other in one column. Whatever is deeper is left out. */
   static final int MOST = 8;
   /** So thick is one whose underside nobody knows. */
   static final int THICK = 16;
   /** The part of the settings. Off, a column of these worlds is only its highest block, as in all others. Only tests change it later. */
   static boolean on = UraniumMixinPlugin.states().isOn("distant.island_undersides");
   /** Only for tests: also in worlds without a floor that aren't the game's End. */
   static boolean anywhere;
   /** 0: nothing is known about this column. */
   final byte[] count;
   /** The block above the highest one. That of the first island may be old, the ground of the tile is right. */
   final short[] top;
   /** The lowest block. */
   final short[] bottom;
   /** What lies on top. Empty for the first one, the tile knows that itself. */
   final @Nullable BlockState[] block;

   Islands(int columns) {
      this.count = new byte[columns];
      this.top = new short[columns * MOST];
      this.bottom = new short[columns * MOST];
      this.block = new BlockState[columns * MOST];
   }

   /** For worlds whose seed nobody knows. */
   public static boolean isOpen(ResourceKey<Level> dimension) {
      return on && dimension == Level.END;
   }

   boolean has(int i) {
      return this.count[i] != 0;
   }

   int top(int i, int number) {
      return this.top[i * MOST + number];
   }

   int bottom(int i, int number) {
      return this.bottom[i * MOST + number];
   }

   @Nullable BlockState block(int i, int number) {
      return this.block[i * MOST + number];
   }

   /** From the highest to the lowest. */
   void add(int i, int top, int bottom, @Nullable BlockState block) {
      if (this.count[i] < MOST) {
         int at = i * MOST + this.count[i]++;
         this.top[at] = (short)top;
         this.bottom[at] = (short)bottom;
         this.block[at] = block;
      }
   }

   /** For files: whether any column has that many, and one number of all columns. */
   boolean reaches(int number) {
      for (byte count : this.count) {
         if (count > number) {
            return true;
         }
      }

      return false;
   }

   short[] tops(int number) {
      return every(this.top, number);
   }

   short[] bottoms(int number) {
      return every(this.bottom, number);
   }

   private static short[] every(short[] all, int number) {
      short[] some = new short[all.length / MOST];

      for (int i = 0; i < some.length; i++) {
         some[i] = all[i * MOST + number];
      }

      return some;
   }

   @Nullable BlockState[] blocks(int number) {
      BlockState[] some = new BlockState[this.count.length];

      for (int i = 0; i < some.length; i++) {
         some[i] = number < this.count[i] ? this.block(i, number) : null;
      }

      return some;
   }

   void clear(int i) {
      this.count[i] = 0;
      Arrays.fill(this.block, i * MOST, (i + 1) * MOST, null);
   }

   /** The ground of the first island after water, air or stone of the world's rules came into it. */
   void raise(int i, int ground) {
      if (this.has(i)) {
         this.top[i * MOST] = (short)(ground + 1);
         this.bottom[i * MOST] = (short)Math.min(this.bottom[i * MOST], ground);
      }
   }

   void set(int i, Islands other, int j) {
      this.count[i] = other.count[j];
      System.arraycopy(other.top, j * MOST, this.top, i * MOST, MOST);
      System.arraycopy(other.bottom, j * MOST, this.bottom, i * MOST, MOST);
      System.arraycopy(other.block, j * MOST, this.block, i * MOST, MOST);
   }

   static boolean isSame(@Nullable Islands one, int i, @Nullable Islands other, int j) {
      int count = one == null ? 0 : one.count[i];
      if (count != (other == null ? 0 : other.count[j])) {
         return false;
      }

      for (int k = 0; k < count; k++) {
         if (one.top(i, k) != other.top(j, k) || one.bottom(i, k) != other.bottom(j, k) || one.block(i, k) != other.block(j, k)) {
            return false;
         }
      }

      return true;
   }

   /** A column of explored land from before undersides were kept: only its highest ground and the largest room below that. What the seed says there helps. */
   void guess(int i, int ground, @Nullable Hollows hollows, int j) {
      int[] tops = new int[this.count[i]];
      int[] bottoms = new int[tops.length];

      for (int k = 0; k < tops.length; k++) {
         tops[k] = this.top(i, k);
         bottoms[k] = this.bottom(i, k);
      }

      this.clear(i);
      if (ground != LandTile.NONE) {
         boolean open = hollows != null && hollows.has(j);
         this.add(i, ground + 1, open ? hollows.roof[j] : end(tops, bottoms, ground), null);
         if (open && hollows.ground[j] != LandTile.NONE) {
            this.add(i, hollows.ground[j] + 1, end(tops, bottoms, hollows.ground[j]), hollows.top[j]);
         }
      }
   }

   private static int end(int[] tops, int[] bottoms, int y) {
      for (int k = 0; k < tops.length; k++) {
         if (y < tops[k] && y >= bottoms[k]) {
            return bottoms[k];
         }
      }

      return y + 1 - THICK;
   }

   /** Null in all worlds with a floor. */
   static @Nullable Islands of(LandTile tile) {
      if (!tile.isOpen) {
         return null;
      }

      Islands islands = tile.islands();
      for (int i = 0; i < tile.ground.length; i++) {
         if (!islands.has(i) && tile.ground[i] != LandTile.NONE) {
            islands.guess(i, tile.ground[i], tile.hollows, i);
         }
      }

      return islands;
   }

   static BlockState orStone(@Nullable BlockState block) {
      return block == null ? Blocks.STONE.defaultBlockState() : block;
   }
}
