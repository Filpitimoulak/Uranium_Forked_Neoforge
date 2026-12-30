package dev.uranium.client.mixin.distant.land;

import dev.uranium.client.distant.DistantLand;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
   @Shadow
   public abstract ServerLevel overworld();

   @Inject(method = "createLevels", at = @At("TAIL"))
   private void uranium$expectDistantLand(CallbackInfo ci) {
      if ((Object)this instanceof IntegratedServer) {
         DistantLand.expect(this.overworld());
      }
   }
}
