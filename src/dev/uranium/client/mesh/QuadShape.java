package dev.uranium.client.mesh;

import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

public final class QuadShape {
   private static final float LOW = 1.0E-4F;
   private static final float HIGH = 0.9999F;
   final boolean partial;
   private final boolean onSide;
   private final boolean flat;
   final float[] sizes;

   private QuadShape(BakedQuad quad) {
      float minX = 32.0F;
      float minY = 32.0F;
      float minZ = 32.0F;
      float maxX = -32.0F;
      float maxY = -32.0F;
      float maxZ = -32.0F;

      for (int i = 0; i < 4; i++) {
         Vector3fc corner = quad.position(i);
         minX = Math.min(minX, corner.x());
         minY = Math.min(minY, corner.y());
         minZ = Math.min(minZ, corner.z());
         maxX = Math.max(maxX, corner.x());
         maxY = Math.max(maxY, corner.y());
         maxZ = Math.max(maxZ, corner.z());
      }

      boolean insideX = minX >= 1.0E-4F || maxX <= 0.9999F;
      boolean insideY = minY >= 1.0E-4F || maxY <= 0.9999F;
      boolean insideZ = minZ >= 1.0E-4F || maxZ <= 0.9999F;
      switch (quad.direction().getAxis()) {
         case X:
            this.partial = insideY || insideZ;
            this.flat = minX == maxX;
            break;
         case Y:
            this.partial = insideX || insideZ;
            this.flat = minY == maxY;
            break;
         default:
            this.partial = insideX || insideY;
            this.flat = minZ == maxZ;
      }
      this.onSide = switch (quad.direction()) {
         case DOWN -> minY < 1.0E-4F;
         case UP -> maxY > 0.9999F;
         case NORTH -> minZ < 1.0E-4F;
         case SOUTH -> maxZ > 0.9999F;
         case WEST -> minX < 1.0E-4F;
         case EAST -> maxX > 0.9999F;
      };
      this.sizes = new float[]{minY, maxY, minZ, maxZ, minX, maxX, 1.0F - minY, 1.0F - maxY, 1.0F - minZ, 1.0F - maxZ, 1.0F - minX, 1.0F - maxX};
   }

   static QuadShape of(BakedQuad quad) {
      QuadShape.Holder holder = (QuadShape.Holder)(Object)quad;
      QuadShape shape = holder.uranium$shape();
      if (shape == null) {
         shape = new QuadShape(quad);
         holder.uranium$setShape(shape);
      }

      return shape;
   }

   boolean outside(BlockState state, BlockGetter level, BlockPos pos) {
      return this.flat && (this.onSide || state.isCollisionShapeFullBlock(level, pos));
   }

   public interface Holder {
      @Nullable QuadShape uranium$shape();

      void uranium$setShape(QuadShape var1);
   }
}
