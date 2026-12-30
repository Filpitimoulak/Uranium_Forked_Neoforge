package dev.uranium.client.mesh;

import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

public final class FabricShape {
   private static final float LOW = 1.0E-4F;
   private static final float HIGH = 0.9999F;
   final Direction side;
   final int @Nullable [] corners;
   final float @Nullable [] weights;
   private final boolean flat;
   private final boolean onSide;

   private FabricShape(BakedQuad quad) {
      this.side = sideOf(quad);
      int axis = this.side.getAxis().ordinal();
      this.flat = isFlat(quad, axis);
      float depth = at(quad, 0, axis);
      this.onSide = this.flat && (this.side.getAxisDirection() == AxisDirection.POSITIVE ? depth >= 0.9999F : depth <= 1.0E-4F);
      int side = this.side.get3DDataValue();
      if (coversWholeSide(quad, this.side)) {
         this.corners = new int[4];
         this.weights = null;
         int first = firstCorner(quad, this.side);

         for (int i = 0; i < 4; i++) {
            this.corners[i] = FabricLight.CORNERS[side * 4 + (first + i & 3)];
         }
      } else {
         this.corners = null;
         this.weights = new float[16];

         for (int i = 0; i < 4; i++) {
            weigh(this.side, inside(quad.position(i).x()), inside(quad.position(i).y()), inside(quad.position(i).z()), this.weights, i * 4);
         }
      }
   }

   static FabricShape of(BakedQuad quad) {
      FabricShape.Holder holder = (FabricShape.Holder)(Object)quad;
      FabricShape shape = holder.uranium$fabricShape();
      if (shape == null) {
         shape = new FabricShape(quad);
         holder.uranium$setFabricShape(shape);
      }

      return shape;
   }

   boolean outside(BlockState state, BlockGetter level, BlockPos pos) {
      return this.onSide || this.flat && state.isCollisionShapeFullBlock(level, pos);
   }

   private static float at(BakedQuad quad, int corner, int axis) {
      Vector3fc position = quad.position(corner);

      return switch (axis) {
         case 0 -> position.x();
         case 1 -> position.y();
         default -> position.z();
      };
   }

   private static float inside(float value) {
      return value < 0.0F ? 0.0F : (value > 1.0F ? 1.0F : value);
   }

   private static boolean isFlat(BakedQuad quad, int axis) {
      float first = at(quad, 0, axis);
      return Mth.equal(first, at(quad, 1, axis)) && Mth.equal(first, at(quad, 2, axis)) && Mth.equal(first, at(quad, 3, axis));
   }

   private static Direction sideOf(BakedQuad quad) {
      if (isFlat(quad, quad.direction().getAxis().ordinal())) {
         return quad.direction();
      }

      Vector3fc a = quad.position0();
      Vector3fc b = quad.position1();
      Vector3fc c = quad.position2();
      Vector3fc d = quad.position3();
      float acX = c.x() - a.x();
      float acY = c.y() - a.y();
      float acZ = c.z() - a.z();
      float bdX = d.x() - b.x();
      float bdY = d.y() - b.y();
      float bdZ = d.z() - b.z();
      float x = acY * bdZ - acZ * bdY;
      float y = acZ * bdX - acX * bdZ;
      float z = acX * bdY - acY * bdX;
      float length = (float)Math.sqrt(x * x + y * y + z * z);
      if (length != 0.0F) {
         x /= length;
         y /= length;
         z /= length;
      }

      float longest = Math.abs(y);
      Direction side = y > 0.0F ? Direction.UP : Direction.DOWN;
      if (Math.abs(x) > longest) {
         longest = Math.abs(x);
         side = x > 0.0F ? Direction.EAST : Direction.WEST;
      }

      return Math.abs(z) > longest ? (z > 0.0F ? Direction.SOUTH : Direction.NORTH) : side;
   }

   private static boolean coversWholeSide(BakedQuad quad, Direction side) {
      int first = side.getAxis() == Axis.Y ? 0 : 1;
      int second = side.getAxis() == Axis.Z ? 0 : 2;
      int found = 0;

      for (int i = 0; i < 4; i++) {
         float a = at(quad, i, first);
         float b = at(quad, i, second);
         if (a > 1.0E-4F && !(a >= 0.9999F) || b > 1.0E-4F && !(b >= 0.9999F)) {
            return false;
         }

         found |= 1 << (a <= 1.0E-4F ? 0 : 2) + (b <= 1.0E-4F ? 0 : 1);
      }

      return found == 15;
   }

   private static int firstCorner(BakedQuad quad, Direction side) {
      float x = quad.position0().x();
      float y = quad.position0().y();
      float z = quad.position0().z();

      boolean first = switch (side) {
         case EAST -> z < 0.9999F;
         case WEST -> z > 1.0E-4F;
         case NORTH -> x < 0.9999F;
         default -> x > 1.0E-4F;
      };

      boolean second = switch (side) {
         case UP -> z > 1.0E-4F;
         case DOWN -> z < 0.9999F;
         default -> y < 0.9999F;
      };
      return (first ? 1 : 0) ^ (second ? 3 : 0);
   }

   private static void weigh(Direction side, float x, float y, float z, float[] weights, int at) {
      float u = side.getAxis() == Axis.Y ? x : y;
      float v = side.getAxis() == Axis.Z ? x : z;
      switch (side) {
         case EAST:
         case DOWN:
            set(weights, at, (1.0F - u) * v, (1.0F - u) * (1.0F - v), u * (1.0F - v), u * v);
            break;
         case WEST:
         case UP:
            set(weights, at, u * v, u * (1.0F - v), (1.0F - u) * (1.0F - v), (1.0F - u) * v);
            break;
         case NORTH:
            set(weights, at, u * (1.0F - v), u * v, (1.0F - u) * v, (1.0F - u) * (1.0F - v));
            break;
         case SOUTH:
            set(weights, at, u * (1.0F - v), (1.0F - u) * (1.0F - v), (1.0F - u) * v, u * v);
      }
   }

   private static void set(float[] weights, int at, float a, float b, float c, float d) {
      weights[at] = a;
      weights[at + 1] = b;
      weights[at + 2] = c;
      weights[at + 3] = d;
   }

   public interface Holder {
      @Nullable FabricShape uranium$fabricShape();

      void uranium$setFabricShape(FabricShape var1);
   }
}
