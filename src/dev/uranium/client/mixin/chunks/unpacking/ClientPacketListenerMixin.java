package dev.uranium.client.mixin.chunks.unpacking;

import dev.uranium.client.chunk.UnpackedChunk;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ChunkBatchSizeCalculator;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
   @Shadow
   private ClientLevel level;
   @Shadow
   @Final
   private ChunkBatchSizeCalculator chunkBatchSizeCalculator;

   @Inject(method = "handleLevelChunkWithLight", at = @At("HEAD"))
   private void uranium$unpackAhead(ClientboundLevelChunkWithLightPacket packet, CallbackInfo ci) {
      if (!Minecraft.getInstance().packetProcessor().isSameThread()) {
         long start = Util.getNanos();
         UnpackedChunk.prepare(this.level, packet.chunkData());
         ((UnpackedChunk.BatchTime)this.chunkBatchSizeCalculator).uranium$leaveOut(Util.getNanos() - start);
      }
   }
}
