package dev.uranium.client.mixin.timers;

import dev.uranium.client.timer.PassTimers;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ChunkPacketsMixin {
   @Inject(method = "handleLevelChunkWithLight", at = @At("HEAD"))
   private void uranium$newChunk(CallbackInfo ci) {
      PassTimers.enterNewChunk();
   }

   @Inject(method = "handleForgetLevelChunk", at = @At("HEAD"))
   private void uranium$oldChunk(CallbackInfo ci) {
      PassTimers.enterOldChunk();
   }

   @Inject(method = {"handleLevelChunkWithLight", "handleForgetLevelChunk"}, at = @At("RETURN"))
   private void uranium$done(CallbackInfo ci) {
      PassTimers.leave();
   }
}
