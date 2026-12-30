package dev.uranium.mixin.world.chunk_tickets;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import java.util.Iterator;
import net.minecraft.server.level.Ticket;
import net.minecraft.world.level.TicketStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Whenever something looks at a chunk, the chunk gets a ticket that runs out a moment later. Then the game works out again how
 * well the chunk and its neighbours have to be loaded, even if another ticket asks for more anyway. The lowest level counts.
 */
@Mixin(TicketStorage.class)
abstract class TicketStorageMixin {
	/** The lowest level that was removed plus one. Zero means that nothing was removed. */
	@Unique
	private static void uranium$note(LocalIntRef lowest, int level) {
		lowest.set(lowest.get() == 0 ? level + 1 : Math.min(lowest.get(), level + 1));
	}

	@WrapOperation(method = "removeTicketIf", at = @At(value = "INVOKE", target = "Ljava/util/Iterator;remove()V"))
	private void uranium$whatIsRemoved(Iterator<Ticket> tickets, Operation<Void> original, @Local(name = "ticket") Ticket ticket, @Share("loading") LocalIntRef loading, @Share("simulation") LocalIntRef simulation) {
		original.call(tickets);
		if (ticket.getType().doesLoad()) {
			uranium$note(loading, ticket.getTicketLevel());
		}

		if (ticket.getType().doesSimulate()) {
			uranium$note(simulation, ticket.getTicketLevel());
		}
	}

	@WrapOperation(method = "removeTicketIf", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/TicketStorage$ChunkUpdated;update(JIZ)V", ordinal = 0))
	private void uranium$updateLoading(TicketStorage.ChunkUpdated listener, long chunk, int level, boolean decreased, Operation<Void> original, @Share("loading") LocalIntRef loading) {
		if (loading.get() - 1 < level) {
			original.call(listener, chunk, level, decreased);
		}

		loading.set(0);
	}

	@WrapOperation(method = "removeTicketIf", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/TicketStorage$ChunkUpdated;update(JIZ)V", ordinal = 1))
	private void uranium$updateSimulation(TicketStorage.ChunkUpdated listener, long chunk, int level, boolean decreased, Operation<Void> original, @Share("simulation") LocalIntRef simulation) {
		if (simulation.get() - 1 < level) {
			original.call(listener, chunk, level, decreased);
		}

		simulation.set(0);
	}
}
