package dev.uranium.mixin.world.explosions;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.uranium.compat.StandsInFor;
import dev.uranium.world.Blast;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Blocks are asked less often than the game asks them, and some of these methods not at all. So every hook there counts, also one at its start. */
@StandsInFor(
   {
         "net.minecraft.world.level.ServerExplosion.calculateExplodedPositions",
         "net.minecraft.world.level.ServerExplosion.getSeenPercent",
         "net.minecraft.world.level.ExplosionDamageCalculator.getBlockExplosionResistance",
         "net.minecraft.world.level.ExplosionDamageCalculator.shouldBlockExplode",
         "net.minecraft.world.level.EntityBasedExplosionDamageCalculator.getBlockExplosionResistance",
         "net.minecraft.world.level.EntityBasedExplosionDamageCalculator.shouldBlockExplode",
         "net.minecraft.world.entity.Entity.getBlockExplosionResistance",
         "net.minecraft.world.entity.Entity.shouldBlockExplode",
         "net.minecraft.world.level.BlockGetter.clip",
         "net.minecraft.world.level.BlockGetter.traverseBlocks",
         "net.minecraft.world.level.Level.clip",
         "net.minecraft.server.level.ServerLevel.clip"
   }
)
@Mixin(ServerExplosion.class)
abstract class ServerExplosionMixin {
   @Shadow
   @Final
   private ServerLevel level;
   @Shadow
   @Final
   private Vec3 center;
   @Shadow
   @Final
   private @Nullable Entity source;
   @Shadow
   @Final
   private float radius;
   @Shadow
   @Final
   private ExplosionDamageCalculator damageCalculator;

   @WrapMethod(method = "calculateExplodedPositions")
   private List<BlockPos> uranium$askEachBlockOnce(Operation<List<BlockPos>> original) {
      List<BlockPos> blocks = Blast.used() ? Blast.blocks(this.level, (Explosion)this, this.damageCalculator, this.source, this.center, this.radius) : null;
      return blocks != null ? blocks : (List<BlockPos>)original.call(new Object[0]);
   }

   @WrapMethod(method = "getSeenPercent")
   private static float uranium$passAir(Vec3 center, Entity entity, Operation<Float> original) {
      // A mod's level may keep its blocks itself, then it has no chunks to read them from.
      if (!Blast.used() || entity.level().getClass() != ServerLevel.class) {
         return original.call(center, entity);
      }

      AABB box = entity.getBoundingBox();
      double xs = 1.0 / ((box.maxX - box.minX) * 2.0 + 1.0);
      double ys = 1.0 / ((box.maxY - box.minY) * 2.0 + 1.0);
      double zs = 1.0 / ((box.maxZ - box.minZ) * 2.0 + 1.0);
      if (xs < 0.0 || ys < 0.0 || zs < 0.0) {
         return 0.0F;
      }

      double xOffset = (1.0 - Math.floor(1.0 / xs) * xs) / 2.0;
      double zOffset = (1.0 - Math.floor(1.0 / zs) * zs) / 2.0;
      Blast.Sight sight = new Blast.Sight();
      int hits = 0;
      int count = 0;

      for (double xx = 0.0; xx <= 1.0; xx += xs) {
         for (double yy = 0.0; yy <= 1.0; yy += ys) {
            for (double zz = 0.0; zz <= 1.0; zz += zs) {
               if (Blast.seesThrough(
                  entity.level(),
                  entity,
                  sight,
                  Mth.lerp(xx, box.minX, box.maxX) + xOffset,
                  Mth.lerp(yy, box.minY, box.maxY),
                  Mth.lerp(zz, box.minZ, box.maxZ) + zOffset,
                  center
               )) {
                  hits++;
               }

               count++;
            }
         }
      }

      return (float)hits / count;
   }
}
