package dev.uranium.client.sky;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

public final class CloudFaces {
   private static final VarHandle INT = MethodHandles.byteArrayViewVarHandle(int[].class, ByteOrder.LITTLE_ENDIAN);
   private static final VarHandle LONG = MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.LITTLE_ENDIAN);
   private static final int FACE_SIZE = 3;
   private static final int MOST_FACES = 10;
   private static final int USUAL_FACES = 4;
   private static final int STRETCH = 1024;
   private static final int NEAR = 13;
   private static final int WEST_FREE = 1;
   private static final int SOUTH_FREE = 2;
   private static final int EAST_FREE = 4;
   private static final int NORTH_FREE = 8;
   private static final int CLOUD = 16;
   private static final int INSIDE = 16;
   private static final int FLAT = 32;
   private static final int AROUND = 268435456;
   private int radius = -1;
   private int[] faces = new int[0];
   private int[] cells = new int[0];
   private long @Nullable [] texture;
   private byte[] kinds = new byte[0];
   private byte[] out = new byte[65536];
   private static final Direction[] ORDER = new Direction[]{Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

   private static int side(Direction direction) {
      return switch (direction) {
         case NORTH -> 8;
         case SOUTH -> 2;
         case WEST -> 1;
         case EAST -> 4;
         default -> 0;
      };
   }

   private void setRadius(int radius) {
      this.radius = radius;
      int side = 2 * radius + 1;
      int[] faces = new int[side * side];
      int[] cells = new int[side * side];
      int count = 0;

      for (int ring = 0; ring <= 2 * radius; ring++) {
         for (int x = -ring; x <= ring; x++) {
            int z = ring - Math.abs(x);
            if (z <= radius && x * x + z * z <= radius * radius) {
               for (int way = z == 0 ? 1 : -1; way <= 1; way += 2) {
                  faces[count] = describe(x, z * way);
                  cells[count++] = x + radius | z * way + radius << 16;
               }
            }
         }
      }

      this.faces = Arrays.copyOf(faces, count);
      this.cells = Arrays.copyOf(cells, count);
   }

   private static int describe(int x, int z) {
      int sides = (z > 0 ? 8 : (z < 0 ? 2 : 0)) | (x > 0 ? 1 : (x < 0 ? 4 : 0));
      return x >> 1 & 0xFF | (z >> 1 & 0xFF) << 8 | ((x & 1) << 7 | (z & 1) << 6) << 16 | sides << 24 | (Math.abs(x) <= 1 && Math.abs(z) <= 1 ? 268435456 : 0);
   }

   private void setTexture(long[] texture) {
      this.texture = texture;
      this.kinds = new byte[texture.length];

      for (int i = 0; i < texture.length; i++) {
         this.kinds[i] = (byte)(texture[i] == 0L ? 0L : 16L | texture[i] & 15L);
      }
   }

   public void list(long[] texture, int width, int height, int centerX, int centerZ, int radius, CloudFaces.Camera camera, boolean flat, ByteBuffer target) {
      if (radius != this.radius) {
         this.setRadius(radius);
      }

      if (texture != this.texture) {
         this.setTexture(texture);
      }

      int[] columns = new int[2 * radius + 1];
      int[] rows = new int[2 * radius + 1];

      for (int i = 0; i < columns.length; i++) {
         columns[i] = Math.floorMod(centerX + i - radius, width);
         rows[i] = Math.floorMod(centerZ + i - radius, height) * width;
      }

      int at = 0;
      int near = flat ? this.cells.length : Math.min(13, this.cells.length);

      for (int i = 0; i < near; i++) {
         int kind = this.kinds[columns[this.cells[i] & 65535] + rows[this.cells[i] >>> 16]];
         if (kind != 0) {
            this.ensure(at + 30 + 1);
            at = flat ? add(this.out, at, this.faces[i], Direction.DOWN, 32) : this.addNear(at, this.faces[i], kind, camera);
         }
      }

      for (int from = near; from < this.cells.length; from += 1024) {
         this.ensure(at + 12288 + 8);
         at = this.addStretch(at, from, Math.min(this.cells.length, from + 1024), columns, rows, camera);
      }

      target.put(this.out, 0, at);
   }

   private void ensure(int size) {
      if (size > this.out.length) {
         this.out = Arrays.copyOf(this.out, Math.max(size, this.out.length * 2));
      }
   }

   private int addStretch(int at, int from, int to, int[] columns, int[] rows, CloudFaces.Camera camera) {
      byte[] kinds = this.kinds;
      int[] faces = this.faces;
      int[] cells = this.cells;
      byte[] out = this.out;
      long[] first = camera.first;
      long[] second = camera.second;
      int[] sizes = camera.sizes;

      for (int i = from; i < to; i++) {
         int cell = cells[i];
         int face = faces[i];
         int kind = kinds[columns[cell & 65535] + rows[cell >>> 16]] & (face >> 24 | 16) & 31;
         long twice = (face & 16777215L) * 16777217L;
         LONG.set((byte[])out, (int)at, (long)(twice | first[kind]));
         LONG.set((byte[])out, (int)(at + 6), (long)(twice | second[kind]));
         at += sizes[kind];
      }

      return at;
   }

   private int addNear(int at, int face, int kind, CloudFaces.Camera camera) {
      for (Direction direction : ORDER) {
         if (direction.getAxis().isVertical() ? Arrays.asList(camera.always).contains(direction) : (kind & face >> 24 & side(direction)) != 0) {
            at = add(this.out, at, face, direction, 0);
         }
      }

      if ((face & 268435456) != 0) {
         for (Direction direction : Direction.values()) {
            at = add(this.out, at, face, direction, 16);
         }
      }

      return at;
   }

   private static int add(byte[] out, int at, int face, Direction direction, int flags) {
      INT.set((byte[])out, (int)at, (int)(face | (direction.get3DDataValue() | flags) << 16));
      return at + 3;
   }

   public enum Camera {
      ABOVE(Direction.UP),
      INSIDE(Direction.UP, Direction.DOWN),
      BELOW(Direction.DOWN);

      private final Direction[] always;
      private final long[] first = new long[32];
      private final long[] second = new long[32];
      private final int[] sizes = new int[32];

      Camera(Direction... always) {
         this.always = always;

         for (int kind = 16; kind < 32; kind++) {
            int count = 0;

            for (Direction direction : CloudFaces.ORDER) {
               if (direction.getAxis().isVertical() ? Arrays.asList(always).contains(direction) : (kind & CloudFaces.side(direction)) != 0) {
                  if (count < 4) {
                     long[] pair = count < 2 ? this.first : this.second;
                     pair[kind] |= (long)direction.get3DDataValue() << 16 + count % 2 * 24;
                  }

                  count++;
               }
            }

            this.sizes[kind] = count * 3;
         }
      }
   }
}
