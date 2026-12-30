package dev.uranium.client.entity;

import java.lang.ref.WeakReference;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * entities.own_body: whoever flies faster than chunks arrive is always in a section that isn't built, and the game draws nothing that stands in one. In third person the player's own body was gone,
 * with far land all around. So the player and what they ride, with everybody on it, don't ask for their section. Nobody else, and nothing in first person.
 */
public final class OwnBody {
   private static final int DAYLIGHT = LightCoordsUtil.pack(0, 15);
   private static final int DARK = LightCoordsUtil.pack(0, 0);
   private static @Nullable WeakReference<Level> level;
   private static int last;

   private OwnBody() {
   }

   /** Whether this is the player that the camera looks at from outside, or rides with them. */
   public static boolean is(Entity entity) {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer player = minecraft.player;
      if (player == null || entity != player && !player.isPassenger()) {
         return false;
      }

      Camera camera = minecraft.gameRenderer.mainCamera();
      return camera.isDetached() && camera.entity() == player && !player.isSpectator() && (entity == player || entity.getRootVehicle() == player.getRootVehicle());
   }

   /**
    * The light where the chunk hasn't arrived. Beside a chunk that is there the game has only zeros for it, so the body would turn black and back. It keeps the light it had last until there is some
    * again, and has daylight if there was none before.
    */
   public static int light(Entity entity, BlockPos place, int light) {
      if (!is(entity)) {
         return light;
      }

      Level now = entity.level();
      boolean isSame = level != null && level.get() == now;
      if (isKnown(now, place)) {
         if (!isSame) {
            level = new WeakReference<>(now);
         }

         last = light;
         return light;
      }

      return isSame ? last : now.dimensionType().hasSkyLight() ? DAYLIGHT : DARK;
   }

   private static boolean isKnown(Level level, BlockPos place) {
      int x = SectionPos.blockToSectionCoord(place.getX());
      int z = SectionPos.blockToSectionCoord(place.getZ());
      return !(level instanceof ClientLevel client)
         || client.getChunkSource().hasChunk(x, z) && client.getLightEngine().lightOnInColumn(SectionPos.getZeroNode(x, z));
   }
}
