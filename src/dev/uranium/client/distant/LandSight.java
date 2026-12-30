package dev.uranium.client.distant;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import dev.uranium.distant.KnownLand;
import dev.uranium.distant.LandColors;
import dev.uranium.distant.LandLight;
import dev.uranium.distant.LandQuads;
import dev.uranium.distant.LandView;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What far land draws where somebody looks, for a report. Only the graphics card has the rectangles, so those of the tiles along the way are read
 * back, and the way is followed through them as distant_land.vsh puts them there.
 */
final class LandSight {
   private static final int QUAD_BYTES = 8;
   /** The nearest ones. Where somebody looks along flat land there can be many. */
   private static final int MOST = 256;
   private static final int NORTH = 0;
   private static final int WEST = 1;
   private static final int UP = 2;
   private static final int EAST = 3;
   private static final int SOUTH = 4;
   private static final int WATER = 5;
   private static final int DOWN = 6;
   /** The number of LandLight for what glows. */
   private static final int GLOWS = 9;
   private static final String[] FACES = new String[]{"north wall", "west wall", "top", "east wall", "south wall", "surface of water or lava", "ceiling"};

   private LandSight() {
   }

   /** On the render thread. The answer comes some frames later, null if there is no land on this way. */
   static CompletableFuture<@Nullable Hit> look(LandMemory memory, List<LandPiece> chosen, RealChunks real, Vec3 eye, Vec3 way) {
      List<LandPiece> along = along(chosen, eye, way);
      int quads = along.stream().mapToInt(piece -> piece.shape.count()).sum();
      if (quads == 0) {
         return CompletableFuture.completedFuture(null);
      }

      RealChunks then = new RealChunks();
      then.copyDrawn(real);
      GpuBuffer copy = RenderSystem.getDevice().createBuffer(() -> "Uranium report", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long)quads * QUAD_BYTES);
      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
      long at = 0L;

      for (LandPiece piece : along) {
         long bytes = (long)piece.shape.count() * QUAD_BYTES;
         encoder.copyToBuffer(memory.quads().slice((long)piece.first * LandMemory.PAGE * QUAD_BYTES, bytes), copy.slice(at, bytes));
         at += bytes;
      }

      CompletableFuture<@Nullable Hit> answer = new CompletableFuture<>();
      RenderSystem.queueFencedTask(() -> {
         try {
            answer.complete(nearest(copy, along, then, eye, way));
         } catch (RuntimeException e) {
            answer.completeExceptionally(e);
         } finally {
            copy.close();
         }
      });
      return answer;
   }

   private static List<LandPiece> along(List<LandPiece> chosen, Vec3 eye, Vec3 way) {
      List<LandPiece> along = new ArrayList<>();
      Vec3 end = eye.add(way.scale(1.0E8));

      for (LandPiece piece : chosen) {
         AABB box = piece.box.inflate(1.0);
         if (piece.shape.count() > 0 && !piece.gone && (box.contains(eye) || box.clip(eye, end).isPresent())) {
            along.add(piece);
         }
      }

      along.sort(Comparator.comparingDouble(piece -> piece.box.distanceToSqr(eye)));
      return along.size() > MOST ? List.copyOf(along.subList(0, MOST)) : along;
   }

   private static @Nullable Hit nearest(GpuBuffer copy, List<LandPiece> along, RealChunks real, Vec3 eye, Vec3 way) {
      try (var read = copy.map(true, false)) {
         return nearest(read.data().order(ByteOrder.nativeOrder()), along, real, eye, way);
      }
   }

   static @Nullable Hit nearest(ByteBuffer data, List<LandPiece> along, RealChunks real, Vec3 eye, Vec3 way) {
      Hit best = null;
      int at = 0;

      for (LandPiece piece : along) {
         // As in DistantLand.chooseDraws: the walls at the borders of chunks are only drawn beside real ones. Everywhere else they are inside of the ground or in
         // front of a hole, and nobody sees them.
         boolean hasSeams = real.covers(piece.key, false, 1) > 0;

         for (int i = 0; i < piece.shape.count(); i++, at++) {
            if (!hasSeams && i >= piece.shape.start(LandQuads.SEAM) && i < piece.shape.start(LandQuads.WATER)) {
               continue;
            }

            Hit hit = hit(piece, i, data.getLong(at * QUAD_BYTES), eye, way);
            if (hit != null && (best == null || hit.away < best.away) && !real.isDrawn(hit.x, hit.y, hit.z)) {
               best = hit;
            }
         }
      }

      return best;
   }

   static @Nullable Hit hit(LandPiece piece, int index, long quad, Vec3 eye, Vec3 way) {
      int first = (int)quad;
      int second = (int)(quad >>> 32);
      int level = LandView.level(piece.key);
      double wide = 1 << level;
      int kind = second & 7;
      double fromX = (LandView.tileX(piece.key) * 32.0 + (first & 31)) * wide;
      double fromZ = (LandView.tileZ(piece.key) * 32.0 + (first >> 5 & 31)) * wide;
      double sizeX = ((first >> 10 & 31) + 1) * wide;
      int second5 = first >> 15 & 31;
      double top = (first >>> 20) + LandQuads.LOWEST;
      if (kind == UP || kind == WATER || kind == DOWN) {
         double y = kind == WATER ? top - 1.0 / 9.0 : top;
         // each is only drawn from its own side
         if (way.y == 0.0 || way.y > 0.0 != (kind == DOWN)) {
            return null;
         }

         double away = (y - eye.y) / way.y;
         double x = eye.x + way.x * away;
         double z = eye.z + way.z * away;
         return away > 0.0 && x >= fromX && x < fromX + sizeX && z >= fromZ && z < fromZ + (second5 + 1) * wide
            ? new Hit(piece, index, away, x, y + (kind == DOWN ? 0.01 : -0.01), z, kind, second, LandQuads.light(quad))
            : null;
      }

      if (kind > SOUTH) {
         return null;
      }

      boolean alongX = kind == NORTH || kind == SOUTH;
      boolean ahead = kind == SOUTH || kind == EAST;
      double tall = second >> 3 & 1023;
      // a trunk is one block wide, in the middle of its column
      double inwards = (second5 & 3) == 1 ? 0.5 * (wide - 1.0) : 0.0;
      double plane = (alongX ? fromZ : fromX) + (ahead ? wide - inwards : inwards);
      double speed = alongX ? way.z : way.x;
      if (speed == 0.0 || speed > 0.0 == ahead) {
         return null;
      }

      double away = (plane - (alongX ? eye.z : eye.x)) / speed;
      double y = eye.y + way.y * away;
      double side = alongX ? eye.x + way.x * away : eye.z + way.z * away;
      double from = (alongX ? fromX : fromZ) + inwards;
      double to = (alongX ? fromX : fromZ) + sizeX - inwards;
      if (away <= 0.0 || y > top || y < top - tall || side < from || side >= to) {
         return null;
      }

      double behind = plane + (ahead ? -0.01 : 0.01);
      return new Hit(piece, index, away, alongX ? side : behind, y, alongX ? behind : side, kind, second, LandQuads.light(quad));
   }

   record Hit(LandPiece piece, int index, double away, double x, double y, double z, int kind, int bits, int light) {
      /** Whether the player has been to this column. Coarse tiles count what they show there, not every block of it. */
      boolean isSeen(KnownLand known) {
         int level = LandView.level(this.piece.key);
         return known.isSeen(level, (int)Math.floor(this.x) >> level, (int)Math.floor(this.z) >> level);
      }

      String describe(Function<Integer, String> paint, boolean seen) {
         int level = LandView.level(this.piece.key);
         String text = String.format(
            Locale.ROOT, "%s at %.1f %.1f %.1f, %.0f blocks away%n", FACES[this.kind], this.x, this.y, this.z, this.away
         );
         text += "Tile " + LandView.tileX(this.piece.key) + " " + LandView.tileZ(this.piece.key) + " of level " + level + ", columns " + (1 << level) + " blocks wide, "
            + (this.piece.quick ? "still simple" : "finished") + (this.piece.old ? ", will be made anew" : "") + ", rectangle " + this.index + " of " + this.piece.shape.count()
            + (this.index >= this.piece.shape.start(LandQuads.SEAM) && this.index < this.piece.shape.start(LandQuads.WATER) ? ", a wall at the seam of two tiles" : "") + "\n";
         text += "Way: " + (seen ? "explored" : "worked out from the seed by " + (this.piece.byCard ? "the graphics card" : "the processor")) + ". Light: "
            + LandLight.sky(this.light) + " from the sky, " + LandLight.block(this.light) + " from blocks\n";
         boolean lava = this.kind == WATER && this.light == GLOWS && (this.bits >> 3 & 15) == 0;
         if (this.kind == WATER && !(lava && (this.bits >>> 15 & LandColors.TEXTURED) != 0)) {
            // no rectangle names a picture there, the shader takes the still water of the game for all of them
            int color = this.bits >>> 15 & 0x7FFF;
            return text + String.format(Locale.ROOT, "%s, colored #%02x%02x%02x%n", lava ? "Lava, one color without a picture" : "Water: minecraft:block/water_still",
               (color >> 10 & 31) * 255 / 31, (color >> 5 & 31) * 255 / 31, (color & 31) * 255 / 31);
         }

         return text + paint.apply(this.bits >>> 15 & 0xFFFF);
      }
   }
}
