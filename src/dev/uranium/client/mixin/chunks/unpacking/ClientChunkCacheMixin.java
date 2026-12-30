package dev.uranium.client.mixin.chunks.unpacking;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.chunk.UnpackedChunk;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientChunkCache.class)
abstract class ClientChunkCacheMixin {
	/** A chunk that is already there keeps its sections and reads the new blocks into them, in case somebody holds on to one. */
	@WrapOperation(method = "replaceWithPacketData", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunk;replaceWithPacketData(IILnet/minecraft/network/protocol/game/ClientboundLevelChunkPacketData;)V", ordinal = 1))
	private void uranium$keepOldSections(LevelChunk chunk, int chunkX, int chunkZ, ClientboundLevelChunkPacketData sent, Operation<Void> original) {
		((UnpackedChunk.Holder) sent).uranium$set(null);
		original.call(chunk, chunkX, chunkZ, sent);
	}
}
