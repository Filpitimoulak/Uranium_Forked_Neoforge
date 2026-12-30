package dev.uranium.world;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EntityBasedExplosionDamageCalculator;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * An explosion sends 1,352 rays through the blocks around it, and most blocks near the middle are met by dozens of them. Here each block is asked once, when the
 * first ray meets it. The rays, their random numbers, the order in which blocks are met first and the sums stay the game's.
 */
public final class Blast {
   /** Only a measurement in one game changes it, between two ticks. */
   private static boolean on = true;

   public static void use(boolean on) {
      Blast.on = on;
   }

   public static boolean used() {
      return on;
   }

   private static final int RAYS = 16 * 16 * 16 - 14 * 14 * 14;
   private static final double[] STEPS = steps();
   /** Larger explosions, which only commands make, go the game's way. */
   private static final int LARGEST_REACH = 40;
   /** Whether entities of this kind leave the resistance of blocks alone, as the game's Entity does. */
   private static final ClassValue<Boolean> PLAIN = new ClassValue<>() {
      @Override
      protected Boolean computeValue(Class<?> type) {
         return declares(type, "getBlockExplosionResistance", Explosion.class, BlockGetter.class, BlockPos.class, BlockState.class, FluidState.class, float.class)
            && declares(type, "shouldBlockExplode", Explosion.class, BlockGetter.class, BlockPos.class, BlockState.class, float.class);
      }

      private static boolean declares(Class<?> type, String name, Class<?>... words) {
         try {
            return type.getMethod(name, words).getDeclaringClass() == Entity.class;
         } catch (ReflectiveOperationException | LinkageError e) {
            return false;
         }
      }
   };

   private Blast() {
   }

   private static double[] steps() {
      double[] steps = new double[RAYS * 3];
      int at = 0;

      for (int xx = 0; xx < 16; xx++) {
         for (int yy = 0; yy < 16; yy++) {
            for (int zz = 0; zz < 16; zz++) {
               if (xx == 0 || xx == 15 || yy == 0 || yy == 15 || zz == 0 || zz == 15) {
                  double xd = xx / 15.0F * 2.0F - 1.0F;
                  double yd = yy / 15.0F * 2.0F - 1.0F;
                  double zd = zz / 15.0F * 2.0F - 1.0F;
                  double d = Math.sqrt(xd * xd + yd * yd + zd * zd);
                  steps[at++] = xd / d * 0.3F;
                  steps[at++] = yd / d * 0.3F;
                  steps[at++] = zd / d * 0.3F;
               }
            }
         }
      }

      return steps;
   }

   /** Null: somebody decides about single blocks, it is very large, or it has no strength (saved data of a creeper or fireball can make it 0 or negative). Then the game does it. */
   public static @Nullable List<BlockPos> blocks(
      ServerLevel level, Explosion explosion, ExplosionDamageCalculator calculator, @Nullable Entity source, Vec3 center, float radius
   ) {
      if (!(radius > 0.0F)) {
         return null;
      }

      Class<?> kind = calculator.getClass();
      if (kind != ExplosionDamageCalculator.class && (kind != EntityBasedExplosionDamageCalculator.class || source == null || !PLAIN.get(source.getClass()))) {
         return null;
      }

      // a ray loses at least 0.225 of at most 1.3 times the radius with each step of 0.3
      double far = (radius * 1.3 / 0.225 + 2.0) * 0.3;
      if (!(far < LARGEST_REACH)) {
         return null;
      }

      int reach = Mth.ceil(far) + 1;
      int side = reach * 2 + 1;
      int x0 = Mth.floor(center.x) - reach;
      int y0 = Mth.floor(center.y) - reach;
      int z0 = Mth.floor(center.z) - reach;
      // what a step in this block takes from the ray; NaN: no ray was here, infinite: outside of the world
      float[] costs = new float[side * side * side];
      Arrays.fill(costs, Float.NaN);
      boolean[] taken = new boolean[costs.length];
      Set<BlockPos> blown = new HashSet<>();

      for (int ray = 0; ray < STEPS.length; ray += 3) {
         float power = radius * (0.7F + level.getRandom().nextFloat() * 0.6F);
         double x = center.x;
         double y = center.y;
         double z = center.z;

         while (power > 0.0F) {
            int blockX = Mth.floor(x);
            int blockY = Mth.floor(y);
            int blockZ = Mth.floor(z);
            int at = ((blockY - y0) * side + blockZ - z0) * side + blockX - x0;
            float cost = costs[at];
            if (cost != cost) {
               cost = costs[at] = cost(level, explosion, calculator, new BlockPos(blockX, blockY, blockZ));
            }

            if (cost == Float.POSITIVE_INFINITY) {
               break;
            }

            power -= cost;
            if (power > 0.0F && !taken[at]) {
               taken[at] = true;
               blown.add(new BlockPos(blockX, blockY, blockZ));
            }

            x += STEPS[ray];
            y += STEPS[ray + 1];
            z += STEPS[ray + 2];
            power -= 0.22500001F;
         }
      }

      return new ObjectArrayList<>(blown);
   }

   private static float cost(ServerLevel level, Explosion explosion, ExplosionDamageCalculator calculator, BlockPos pos) {
      BlockState block = level.getBlockState(pos);
      FluidState fluid = level.getFluidState(pos);
      if (!level.isInWorldBounds(pos)) {
         return Float.POSITIVE_INFINITY;
      }

      Optional<Float> resistance = calculator.getBlockExplosionResistance(explosion, level, pos, block, fluid);
      return resistance.isPresent() ? (resistance.get() + 0.3F) * 0.3F : 0.0F;
   }

   /** Whether nothing solid is between the two, as Level.clip with COLLIDER and no fluids says it, block by block in the same order. Air is passed without asking for its shape. */
   public static boolean seesThrough(Level level, Entity entity, Sight sight, double x, double y, double z, Vec3 to) {
      if (x == to.x && y == to.y && z == to.z) {
         return true;
      }

      double toX = Mth.lerp(-1.0E-7, to.x, x);
      double toY = Mth.lerp(-1.0E-7, to.y, y);
      double toZ = Mth.lerp(-1.0E-7, to.z, z);
      double fromX = Mth.lerp(-1.0E-7, x, to.x);
      double fromY = Mth.lerp(-1.0E-7, y, to.y);
      double fromZ = Mth.lerp(-1.0E-7, z, to.z);
      int blockX = Mth.floor(fromX);
      int blockY = Mth.floor(fromY);
      int blockZ = Mth.floor(fromZ);
      if (sight.blocks(level, entity, blockX, blockY, blockZ, x, y, z, to)) {
         return false;
      }

      double dx = toX - fromX;
      double dy = toY - fromY;
      double dz = toZ - fromZ;
      int signX = Mth.sign(dx);
      int signY = Mth.sign(dy);
      int signZ = Mth.sign(dz);
      double stepX = signX == 0 ? Double.MAX_VALUE : signX / dx;
      double stepY = signY == 0 ? Double.MAX_VALUE : signY / dy;
      double stepZ = signZ == 0 ? Double.MAX_VALUE : signZ / dz;
      double nextX = stepX * (signX > 0 ? 1.0 - Mth.frac(fromX) : Mth.frac(fromX));
      double nextY = stepY * (signY > 0 ? 1.0 - Mth.frac(fromY) : Mth.frac(fromY));
      double nextZ = stepZ * (signZ > 0 ? 1.0 - Mth.frac(fromZ) : Mth.frac(fromZ));

      while (nextX <= 1.0 || nextY <= 1.0 || nextZ <= 1.0) {
         if (nextX < nextY) {
            if (nextX < nextZ) {
               blockX += signX;
               nextX += stepX;
            } else {
               blockZ += signZ;
               nextZ += stepZ;
            }
         } else if (nextY < nextZ) {
            blockY += signY;
            nextY += stepY;
         } else {
            blockZ += signZ;
            nextZ += stepZ;
         }

         if (sight.blocks(level, entity, blockX, blockY, blockZ, x, y, z, to)) {
            return false;
         }
      }

      return true;
   }

   /** What stays the same for all rays to one entity. */
   public static final class Sight {
      private final MutableBlockPos pos = new MutableBlockPos();
      private @Nullable ChunkAccess chunk;
      private int chunkX;
      private int chunkZ;
      private @Nullable CollisionContext context;

      private boolean blocks(Level level, Entity entity, int x, int y, int z, double fromX, double fromY, double fromZ, Vec3 to) {
         this.pos.set(x, y, z);
         if (level.isOutsideBuildHeight(this.pos)) {
            return false;
         }

         if (this.chunk == null || this.chunkX != x >> 4 || this.chunkZ != z >> 4) {
            this.chunkX = x >> 4;
            this.chunkZ = z >> 4;
            this.chunk = level.getChunk(this.chunkX, this.chunkZ);
         }

         BlockState state = this.chunk.getBlockState(this.pos);
         if (state.isAir()) {
            return false;
         }

         if (this.context == null) {
            this.context = CollisionContext.of(entity);
         }

         VoxelShape shape = state.getCollisionShape(level, this.pos, this.context);
         return !shape.isEmpty() && level.clipWithInteractionOverride(new Vec3(fromX, fromY, fromZ), to, this.pos, shape, state) != null;
      }
   }
}
