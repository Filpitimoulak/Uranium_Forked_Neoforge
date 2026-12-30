package dev.uranium.distant;

import java.nio.ByteBuffer;
import java.nio.LongBuffer;
import java.nio.ByteOrder;

public final class CardLand {
   private final ByteBuffer data;
   private final LandPrograms programs;
   private final int level;
   private final int piece;
   private final int pieces;
   private final int columnBytes;

   public CardLand(ByteBuffer data, LandPrograms programs, int level, int piece, int pieces) {
      this.data = data.duplicate().order(ByteOrder.nativeOrder());
      this.programs = programs;
      this.level = level;
      this.piece = piece;
      this.pieces = pieces;
      this.columnBytes = LandPrograms.columnBytes(level);
   }

   public CardLand copy() {
      ByteBuffer copy = ByteBuffer.allocate(this.programs.bytes(this.level));

      for (int i = 0; i < this.programs.resultTextures(); i++) {
         copy.put(this.data.slice((i * this.pieces + this.piece) * this.columnBytes, this.columnBytes));
      }

      copy.put(this.last(copy.remaining()));
      return new CardLand(copy.flip(), this.programs, this.level, 0, 1);
   }

   float number(int number, int column) {
      int texture = number / 4;
      return this.data.getFloat((texture * this.pieces + this.piece) * this.columnBytes + (column * 4 + number % 4) * 4);
   }

   private ByteBuffer last(int bytes) {
      int before = this.programs.resultTextures() * this.pieces * this.columnBytes;
      return this.data.slice(before + this.piece * bytes, bytes).order(ByteOrder.nativeOrder());
   }

   float[] guess(LandTile tile) {
      return this.flat(tile, 0);
   }

   float[] flat(LandTile tile, int number) {
      float[] flat = new float[1156];
      int side = LandPrograms.side(this.level);

      for (int i = 0; i < flat.length; i++) {
         if (side == 34) {
            flat[i] = this.number(number, i);
         } else {
            float x = (tile.blockX(i / 34 - 1) - LandPrograms.firstBlock(this.level, tile.x)) / 4.0F;
            float z = (tile.blockZ(i % 34 - 1) - LandPrograms.firstBlock(this.level, tile.z)) / 4.0F;
            int column = (int)x * side + (int)z;
            float shareX = x - (int)x;
            float shareZ = z - (int)z;
            float left = this.number(number, column) * (1.0F - shareZ) + this.number(number, column + 1) * shareZ;
            float right = this.number(number, column + side) * (1.0F - shareZ) + this.number(number, column + side + 1) * shareZ;
            flat[i] = left * (1.0F - shareX) + right * shareX;
         }
      }

      return flat;
   }

   void copyGround(short[] ground) {
      ByteBuffer heights = this.last(4624);

      for (int i = 0; i < ground.length; i++) {
         ground[i] = (short)heights.getFloat(i * 4);
      }
   }

   void copyTops(short[] ground, int minY) {
      int wide = LandPrograms.wide(this.level);
      int margin = LandBlocks.margin(this.level);
      int words = this.programs.words();
      ByteBuffer blocks = this.last(wide * wide * words * 8);

      for (int i = 0; i < ground.length; i++) {
         int column = (i / 34 - 1 + margin) * wide + i % 34 - 1 + margin;
         ground[i] = -32768;

         for (int word = words - 1; word >= 0; word--) {
            long bits = blocks.getLong((column * words + word) * 8);
            if (bits != 0L) {
               ground[i] = (short)(minY + word * 64 + 63 - Long.numberOfLeadingZeros(bits));
               break;
            }
         }
      }
   }

   /** words: how many of them a column of solid has. That can be more than the ground needs. */
   void copySolid(long[] solid, int words) {
      int wide = LandPrograms.wide(this.level);
      int own = this.programs.words();
      LongBuffer all = this.last(wide * wide * own * 8).asLongBuffer();
      if (words == own) {
         all.get(solid, 0, wide * wide * own);
      } else {
         for (int column = 0; column < wide * wide; column++) {
            all.get(solid, column * words, own);
         }
      }
   }
}
