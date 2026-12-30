package dev.uranium.mixin.world.chunk_search;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.compat.StandsInFor;
import dev.uranium.world.RecentChunks;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Runs where the game's own four chunks didn't help. A chunk that is asked for gets a ticket that keeps it loaded for a moment.
 * That still happens once between two rounds of throwing old tickets away, only not again for every question.
 */
@StandsInFor("net.minecraft.server.level.ServerChunkCache.getChunkFutureMainThread")
@Mixin(ServerChunkCache.class)
abstract class ServerChunkCacheMixin {
	@Unique
	private static final String URANIUM$GET_CHUNK = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;";
	@Unique
	private static final String URANIUM$GET_CHUNK_NOW = "getChunkNow(II)Lnet/minecraft/world/level/chunk/LevelChunk;";
	@Unique
	private static final String URANIUM$STORE = "Lnet/minecraft/server/level/ServerChunkCache;storeInCache(JLnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/chunk/status/ChunkStatus;)V";

	@Unique
	private final RecentChunks uranium$recent = new RecentChunks();

	@Shadow
	protected abstract void storeInCache(long pos, @Nullable ChunkAccess chunk, ChunkStatus status);

	@Inject(method = URANIUM$GET_CHUNK, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerChunkCache;getChunkFutureMainThread(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Ljava/util/concurrent/CompletableFuture;"), cancellable = true)
	private void uranium$find(int x, int z, ChunkStatus status, boolean load, CallbackInfoReturnable<ChunkAccess> cir) {
		if (status == ChunkStatus.FULL) {
			long pos = ChunkPos.pack(x, z);
			ChunkAccess chunk = this.uranium$recent.find(pos, load);
			if (chunk != null) {
				this.storeInCache(pos, chunk, status);
				cir.setReturnValue(chunk);
			}
		}
	}

	@WrapOperation(method = URANIUM$GET_CHUNK, at = @At(value = "INVOKE", target = URANIUM$STORE))
	private void uranium$remember(ServerChunkCache self, long pos, @Nullable ChunkAccess chunk, ChunkStatus status, Operation<Void> original, @Local(argsOnly = true) boolean load) {
		original.call(self, pos, chunk, status);
		if (chunk != null && status == ChunkStatus.FULL) {
			this.uranium$recent.remember(pos, chunk, load);
		}
	}

	@Inject(method = URANIUM$GET_CHUNK_NOW, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerChunkCache;getVisibleChunkIfPresent(J)Lnet/minecraft/server/level/ChunkHolder;"), cancellable = true)
	private void uranium$findNow(int x, int z, CallbackInfoReturnable<LevelChunk> cir) {
		long pos = ChunkPos.pack(x, z);
		if (this.uranium$recent.find(pos, false) instanceof LevelChunk chunk) {
			this.storeInCache(pos, chunk, ChunkStatus.FULL);
			cir.setReturnValue(chunk);
		}
	}

	@WrapOperation(method = URANIUM$GET_CHUNK_NOW, at = @At(value = "INVOKE", target = URANIUM$STORE))
	private void uranium$rememberNow(ServerChunkCache self, long pos, ChunkAccess chunk, ChunkStatus status, Operation<Void> original) {
		original.call(self, pos, chunk, status);
		this.uranium$recent.remember(pos, chunk, false);
	}

	@Inject(method = "clearCache", at = @At("HEAD"))
	private void uranium$forget(CallbackInfo ci) {
		this.uranium$recent.forgetAll();
	}

	/** From here on the next question for a chunk has to renew its ticket. */
	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/TicketStorage;purgeStaleTickets(Lnet/minecraft/server/level/ChunkMap;)V", shift = At.Shift.AFTER))
	private void uranium$forgetTickets(BooleanSupplier haveTime, boolean tickChunks, CallbackInfo ci) {
		this.uranium$recent.forgetAll();
	}
}
