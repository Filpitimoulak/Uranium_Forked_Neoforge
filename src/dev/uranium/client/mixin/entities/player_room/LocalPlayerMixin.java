package dev.uranium.client.mixin.entities.player_room;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@StandsInFor("net.minecraft.world.entity.player.Player.canPlayerFitWithinBlocksAndEntitiesWhen")
@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
   /**
    * Does the player have to crouch? The game asks whether there is room to crouch, and if so and nobody presses the key, whether there is none to stand.
    * With room to stand the answer is no, whatever the first one was. That is nearly always so, and then one search is enough.
    */
   @WrapOperation(
      method = "aiStep",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;canPlayerFitWithinBlocksAndEntitiesWhen(Lnet/minecraft/world/entity/Pose;)Z", ordinal = 0)
   )
   private boolean uranium$standFirst(LocalPlayer player, Pose crouching, Operation<Boolean> original) {
      return (player.isShiftKeyDown() || player.isSleeping() || !original.call(player, Pose.STANDING)) && original.call(player, crouching);
   }
}
