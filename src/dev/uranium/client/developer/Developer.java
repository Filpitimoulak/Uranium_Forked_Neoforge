package dev.uranium.client.developer;

import dev.uranium.developer.FlySpeed;
import dev.uranium.mixin.UraniumMixinPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

public final class Developer {
   private Developer() {
   }

   public static boolean isAvailable() {
      return UraniumMixinPlugin.states().isOn("view.developer");
   }

   public static void worldCanceled() {
      Director.stop();
   }

   public static void beforeFrame() {
      Director.beforeFrame();
   }

   public static void afterFrame() {
      Meter.frameEnded();
   }

   public static boolean canChangeSpeed() {
      Minecraft minecraft = Minecraft.getInstance();
      return minecraft.getSingleplayerServer() != null
         && minecraft.player != null
         && minecraft.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
   }

   public static float flySpeed() {
      return Minecraft.getInstance().player.getAbilities().getFlyingSpeed() / 0.05F;
   }

   public static void setFlySpeed(float times) {
      Minecraft minecraft = Minecraft.getInstance();
      IntegratedServer server = minecraft.getSingleplayerServer();
      if (server != null && minecraft.player != null) {
         minecraft.player.getAbilities().setFlyingSpeed(times * 0.05F);
         server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(minecraft.player.getUUID());
            if (player != null) {
               FlySpeed.set(player, times);
            }
         });
      }
   }
}
