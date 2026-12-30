package dev.uranium.mixin.generation.beards;

import java.util.List;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The game asks every piece of every building near a chunk for each block of one large box. Here each piece is asked only for the blocks it reaches: 12 to one side and 11 to
 * the other, less if it is buried. The pieces come in the game's order and everything left out is 0, so each block adds up the same numbers in the same order.
 */
@Mixin(Beardifier.class)
abstract class BeardifierMixin {
   @Shadow
   @Final
   private List<Beardifier.Rigid> pieces;
   @Shadow
   @Final
   private List<JigsawJunction> junctions;
   @Shadow
   @Final
   private @Nullable BoundingBox affectedBox;

   @Shadow
   private static float getBuryContribution(float dx, float dy, float dz) {
      throw new AssertionError();
   }

   @Shadow
   private static float getBeardContribution(int dx, int dy, int dz, int yToGround) {
      throw new AssertionError();
   }

   @Inject(method = "sampleVolume", at = @At("HEAD"), cancellable = true)
   private void uranium$sampleVolume(SamplerContext context, DensityBuffer buffer, DensityVolume volume, CallbackInfo ci) {
      BoundingBox box = this.affectedBox;
      if (box == null || volume.stepBlockX() != 1 || volume.stepBlockY() != 1 || volume.stepBlockZ() != 1 || !volume.intersects(box)) {
         return;
      }

      List<Beardifier.Rigid> pieces = this.pieces;

      for (int i = 0; i < pieces.size(); i++) {
         if (!uranium$isKnown(pieces.get(i).terrainAdjustment())) {
            return;
         }
      }

      ci.cancel();
      buffer.fill(0.0F);
      float[] out = buffer.asArrayUnsafe();

      for (int i = 0; i < pieces.size(); i++) {
         this.uranium$add(pieces.get(i), box, volume, out);
      }

      List<JigsawJunction> junctions = this.junctions;

      for (int i = 0; i < junctions.size(); i++) {
         JigsawJunction junction = junctions.get(i);
         int middleX = junction.getSourceX();
         int middleY = junction.getSourceGroundY();
         int middleZ = junction.getSourceZ();
         int fromY = Math.max(middleY - 12, Math.max(box.minY(), volume.minBlockY()));
         int toY = Math.min(middleY + 11, Math.min(box.maxY(), volume.maxBlockY()));
         int fromZ = Math.max(middleZ - 12, Math.max(box.minZ(), volume.minBlockZ()));
         int toZ = Math.min(middleZ + 11, Math.min(box.maxZ(), volume.maxBlockZ()));
         int toX = Math.min(middleX + 11, Math.min(box.maxX(), volume.maxBlockX()));
         if (fromY > toY) {
            continue;
         }

         for (int x = Math.max(middleX - 12, Math.max(box.minX(), volume.minBlockX())); x <= toX; x++) {
            for (int z = fromZ; z <= toZ; z++) {
               int index = volume.indexUnchecked(x - volume.minBlockX(), fromY - volume.minBlockY(), z - volume.minBlockZ());

               for (int y = fromY; y <= toY; y++) {
                  out[index++] += getBeardContribution(x - middleX, y - middleY, z - middleZ, y - middleY) * 0.4F;
               }
            }
         }
      }
   }

   /** Another mod can add kinds of its own to the game's five. */
   @Unique
   private static boolean uranium$isKnown(TerrainAdjustment kind) {
      return kind == TerrainAdjustment.NONE
         || kind == TerrainAdjustment.BURY
         || kind == TerrainAdjustment.BEARD_THIN
         || kind == TerrainAdjustment.BEARD_BOX
         || kind == TerrainAdjustment.ENCAPSULATE;
   }

   @Unique
   private void uranium$add(Beardifier.Rigid piece, BoundingBox affected, DensityVolume volume, float[] out) {
      TerrainAdjustment kind = piece.terrainAdjustment();
      if (kind == TerrainAdjustment.NONE) {
         return;
      }

      BoundingBox box = piece.box();
      int ground = box.minY() + piece.groundLevelDelta();
      boolean bury = kind == TerrainAdjustment.BURY;
      boolean thin = kind == TerrainAdjustment.BEARD_THIN;
      boolean around = kind == TerrainAdjustment.ENCAPSULATE;
      // Distances to a box are never below 0, so there it is 11 to both sides. Buried: 6 to the sides and, with half the height, 12 up and down, where it is 0 already.
      int side = bury ? 5 : 11;
      int low = thin ? ground - 12 : (around ? box.minY() - 11 : ground - 11);
      int high = bury || thin ? ground + 11 : box.maxY() + 11;
      int fromY = Math.max(low, Math.max(affected.minY(), volume.minBlockY()));
      int toY = Math.min(high, Math.min(affected.maxY(), volume.maxBlockY()));
      int fromZ = Math.max(box.minZ() - side, Math.max(affected.minZ(), volume.minBlockZ()));
      int toZ = Math.min(box.maxZ() + side, Math.min(affected.maxZ(), volume.maxBlockZ()));
      int fromX = Math.max(box.minX() - side, Math.max(affected.minX(), volume.minBlockX()));
      int toX = Math.min(box.maxX() + side, Math.min(affected.maxX(), volume.maxBlockX()));
      if (fromY > toY) {
         return;
      }

      for (int x = fromX; x <= toX; x++) {
         int dx = Math.max(0, Math.max(box.minX() - x, x - box.maxX()));

         for (int z = fromZ; z <= toZ; z++) {
            int dz = Math.max(0, Math.max(box.minZ() - z, z - box.maxZ()));
            int index = volume.indexUnchecked(x - volume.minBlockX(), fromY - volume.minBlockY(), z - volume.minBlockZ());

            for (int y = fromY; y <= toY; y++) {
               int toGround = y - ground;
               float more;
               if (bury) {
                  more = getBuryContribution(dx, toGround / 2.0F, dz);
               } else if (around) {
                  int dy = Math.max(0, Math.max(box.minY() - y, y - box.maxY()));
                  more = getBuryContribution(dx / 2.0F, dy / 2.0F, dz / 2.0F) * 0.8F;
               } else {
                  int dy = thin ? toGround : Math.max(0, Math.max(ground - y, y - box.maxY()));
                  more = getBeardContribution(dx, dy, dz, toGround) * 0.8F;
               }

               out[index++] += more;
            }
         }
      }
   }
}
