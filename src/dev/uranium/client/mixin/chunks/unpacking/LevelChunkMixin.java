package dev.uranium.client.mixin.chunks.unpacking;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.uranium.client.chunk.UnpackedChunk;
import dev.uranium.compat.StandsInFor;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@StandsInFor({"net.minecraft.world.level.chunk.LevelChunkSection.read", "net.minecraft.world.level.chunk.ChunkAccess.initializeLightSources"})
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
   @Inject(method = "replaceWithPacketData", at = @At("HEAD"))
   private void uranium$putInPlace(
      int chunkX, int chunkZ, ClientboundLevelChunkPacketData sent, CallbackInfo ci, @Share("unpacked") LocalRef<UnpackedChunk> unpacked
   ) {
      unpacked.set(UnpackedChunk.putInto((LevelChunk)(Object)this, sent));
   }

   @WrapWithCondition(
      method = "replaceWithPacketData",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;read(Lnet/minecraft/network/FriendlyByteBuf;)V")
   )
   private boolean uranium$alreadyRead(LevelChunkSection section, FriendlyByteBuf buffer, @Share("unpacked") LocalRef<UnpackedChunk> unpacked) {
      return unpacked.get() == null;
   }

   @WrapWithCondition(
      method = "replaceWithPacketData",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunk;initializeLightSources()V")
   )
   private boolean uranium$alreadyKnown(LevelChunk chunk, @Share("unpacked") LocalRef<UnpackedChunk> unpacked) {
      return unpacked.get() == null || !((UnpackedChunk)unpacked.get()).giveLightSources(chunk);
   }
}
