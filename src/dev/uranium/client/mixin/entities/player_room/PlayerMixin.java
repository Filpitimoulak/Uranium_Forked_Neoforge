package dev.uranium.client.mixin.entities.player_room;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.uranium.client.entity.PlayerRoom;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@StandsInFor("net.minecraft.world.entity.player.Player.canPlayerFitWithinBlocksAndEntitiesWhen")
@Mixin(Player.class)
abstract class PlayerMixin {
   @Shadow
   protected abstract Pose getDesiredPose();

   /** Room for the wanted pose is room to swim too, if its box is around the smaller one. So the game's second question comes first and is often enough. */
   @WrapOperation(
      method = "updatePlayerPose",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;canPlayerFitWithinBlocksAndEntitiesWhen(Lnet/minecraft/world/entity/Pose;)Z", ordinal = 0)
   )
   private boolean uranium$wantedFirst(Player player, Pose swimming, Operation<Boolean> original, @Share("fits") LocalRef<Boolean> fits) {
      if (player instanceof LocalPlayer && !player.isSpectator() && !player.isPassenger()) {
         Pose wanted = this.getDesiredPose();
         if (wanted != swimming && PlayerRoom.isAround(player, wanted, swimming)) {
            boolean room = original.call(player, wanted);
            fits.set(room);
            if (room) {
               return true;
            }
         }
      }

      return original.call(player, swimming);
   }

   /** The answer from above. Nothing has moved since. */
   @WrapOperation(
      method = "updatePlayerPose",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;canPlayerFitWithinBlocksAndEntitiesWhen(Lnet/minecraft/world/entity/Pose;)Z", ordinal = 1)
   )
   private boolean uranium$answered(Player player, Pose wanted, Operation<Boolean> original, @Share("fits") LocalRef<Boolean> fits) {
      Boolean room = fits.get();
      return room != null ? room : original.call(player, wanted);
   }
}
