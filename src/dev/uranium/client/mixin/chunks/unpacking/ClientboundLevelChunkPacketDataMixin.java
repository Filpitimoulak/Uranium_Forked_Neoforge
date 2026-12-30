package dev.uranium.client.mixin.chunks.unpacking;

import dev.uranium.client.chunk.UnpackedChunk;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ClientboundLevelChunkPacketData.class)
abstract class ClientboundLevelChunkPacketDataMixin implements UnpackedChunk.Holder {
	@Unique
	private @Nullable UnpackedChunk uranium$unpacked;

	@Override
	public void uranium$set(@Nullable UnpackedChunk unpacked) {
		this.uranium$unpacked = unpacked;
	}

	@Override
	public @Nullable UnpackedChunk uranium$get() {
		return this.uranium$unpacked;
	}
}
