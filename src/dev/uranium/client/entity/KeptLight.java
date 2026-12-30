package dev.uranium.client.entity;

import com.mojang.blaze3d.systems.RenderSystem;
import java.lang.ref.WeakReference;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The light on a mob and the ground its shadow falls on. Blocks and light only change with a tick, a packet, a task or the light update before a frame.
 * Until then the game would find the same again for every mob in every frame.
 */
public final class KeptLight {
   private static final int GROUNDS = 2048;
   /** Tests switch it off to get the game's own way. */
   private static boolean on = true;
   /** Counts everything that may change blocks, light or mobs. Only the render thread writes and reads it. */
   private static int moment = 1;
   private static WeakReference<Level> groundOf = new WeakReference<>(null);
   private static final long[] PLACES = new long[GROUNDS];
   private static final int[] MOMENTS = new int[GROUNDS];
   /** Null: no shadow falls there. */
   private static final @Nullable VoxelShape[] SHAPES = new VoxelShape[GROUNDS];
   private static final float[] BRIGHT = new float[GROUNDS];

   private KeptLight() {
   }

   public static void somethingHappened() {
      moment++;
   }

   public static int moment() {
      return moment;
   }

   public static boolean isUsable(Level level) {
      return on && level instanceof ClientLevel && RenderSystem.isOnRenderThread();
   }

   /** EntityRenderer.extractShadowPiece. What depends on the mob and the camera is worked out each time, in the game's order. */
   public static void addShadow(EntityRenderState state, Level level, float power, BlockPos pos, ChunkAccess chunk) {
      int ground = ground(level, pos, chunk);
      VoxelShape shape = SHAPES[ground];
      if (shape != null) {
         float powerAtDepth = power - (float)(state.y - pos.getY()) * 0.5F;
         float alpha = Math.clamp(powerAtDepth * 0.5F * BRIGHT[ground], 0.0F, 1.0F);
         float x = (float)(pos.getX() - state.x);
         float y = (float)(pos.getY() - state.y);
         float z = (float)(pos.getZ() - state.z);
         state.shadowPieces.add(new EntityRenderState.ShadowPiece(x, y, z, shape, alpha));
      }
   }

   private static int ground(Level level, BlockPos pos, ChunkAccess chunk) {
      if (groundOf.get() != level) {
         groundOf = new WeakReference<>(level);
         moment++;
      }

      long place = pos.asLong();
      int slot = (pos.getX() + pos.getZ() * 37 + pos.getY() * 701) & GROUNDS - 1;
      if (MOMENTS[slot] != moment || PLACES[slot] != place) {
         SHAPES[slot] = null;
         BlockPos below = pos.below();
         BlockState state = chunk.getBlockState(below);
         if (state.getRenderShape() != RenderShape.INVISIBLE) {
            int brightness = level.getMaxLocalRawBrightness(pos);
            if (brightness > 3 && state.isCollisionShapeFullBlock(chunk, below)) {
               VoxelShape shape = state.getShape(chunk, below);
               if (!shape.isEmpty()) {
                  SHAPES[slot] = shape;
                  BRIGHT[slot] = Lightmap.getBrightness(level.dimensionType(), brightness);
               }
            }
         }

         PLACES[slot] = place;
         MOMENTS[slot] = moment;
      }

      return slot;
   }

   /** On every entity. */
   public interface Holder {
      boolean uranium$hasLight(Object renderer, int moment, long place);

      int uranium$light();

      void uranium$keepLight(Object renderer, int moment, long place, int light);
   }
}
