package dev.uranium.mixin.world.block_collisions;

import dev.uranium.world.LargeShapes;
import java.lang.invoke.VarHandle;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The answer is worked out from the palette when it is first needed, and kept up to date from then on. */
@Mixin(LevelChunkSection.class)
abstract class LevelChunkSectionMixin implements LargeShapes {
	@Unique
	private static final byte UNKNOWN = 0;
	@Unique
	private static final byte NO = 1;
	@Unique
	private static final byte MAYBE = 2;

	@Shadow
	@Final
	private PalettedContainer<BlockState> states;

	@Unique
	private byte uranium$reachesOut;

	@Override
	public boolean uranium$mayReachOut() {
		byte known = this.uranium$reachesOut;
		if (known != UNKNOWN) {
			return known == MAYBE;
		}

		if (!this.states.maybeHas(LargeShapes::reachesOut)) {
			this.uranium$reachesOut = NO;
			// Look again, in case another thread placed a fence just before the answer above was written down.
			VarHandle.fullFence();
			if (!this.states.maybeHas(LargeShapes::reachesOut)) {
				return false;
			}
		}

		this.uranium$reachesOut = MAYBE;
		return true;
	}

	@Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("RETURN"))
	private void uranium$noteBlock(int x, int y, int z, BlockState state, boolean checkThreading, CallbackInfoReturnable<BlockState> cir) {
		if (this.uranium$reachesOut != MAYBE && LargeShapes.reachesOut(state)) {
			this.uranium$reachesOut = MAYBE;
		}
	}

	@Inject(method = {"recalcBlockCounts", "read"}, at = @At("RETURN"))
	private void uranium$forget(CallbackInfo ci) {
		this.uranium$reachesOut = UNKNOWN;
	}
}
