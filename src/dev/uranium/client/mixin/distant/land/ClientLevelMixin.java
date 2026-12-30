package dev.uranium.client.mixin.distant.land;

import dev.uranium.client.distant.DistantLand;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
   @Inject(method = "unload", at = @At("HEAD"))
   private void uranium$rememberChunk(LevelChunk chunk, CallbackInfo ci) {
      DistantLand.leave((ClientLevel)(Object)this, chunk);
   }
}
