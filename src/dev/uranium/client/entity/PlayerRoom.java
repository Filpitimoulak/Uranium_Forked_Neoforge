package dev.uranium.client.entity;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

/** Which question about room for the player answers another one. */
public final class PlayerRoom {
   private PlayerRoom() {
   }

   /**
    * Both boxes stand on the same spot and are equally wide, and the outer one is at least as high. Then everything that is in the way of the inner one, a
    * block, a boat or the border of the world, is in the way of the outer one too. Other mods can give a pose any size.
    */
   public static boolean isAround(Player player, Pose outer, Pose inner) {
      EntityDimensions large = player.getDimensions(outer);
      EntityDimensions small = player.getDimensions(inner);
      return large.width() == small.width() && large.height() >= small.height();
   }
}
