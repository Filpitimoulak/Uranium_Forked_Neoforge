package dev.uranium.mixin.world.chunk_heights;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every block that is read needs the lowest height, and in the game's own worlds it never changes. */
@Mixin(ChunkAccess.class)
abstract class ChunkAccessMixin {
	@Shadow
	@Final
	protected LevelHeightAccessor levelHeightAccessor;

	@Unique
	private boolean uranium$isKnown;

	@Unique
	private int uranium$minY;

	@Unique
	private int uranium$height;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void uranium$remember(CallbackInfo ci) {
		// Other mods have worlds for previews and the like, which may not even know their height yet.
		if (this.levelHeightAccessor.getClass().getName().startsWith("net.minecraft.")) {
			this.uranium$minY = this.levelHeightAccessor.getMinY();
			this.uranium$height = this.levelHeightAccessor.getHeight();
			this.uranium$isKnown = true;
		}
	}

	@Inject(method = "getMinY", at = @At("HEAD"), cancellable = true)
	private void uranium$getMinY(CallbackInfoReturnable<Integer> cir) {
		if (this.uranium$isKnown) {
			cir.setReturnValue(this.uranium$minY);
		}
	}

	@Inject(method = "getHeight()I", at = @At("HEAD"), cancellable = true)
	private void uranium$getHeight(CallbackInfoReturnable<Integer> cir) {
		if (this.uranium$isKnown) {
			cir.setReturnValue(this.uranium$height);
		}
	}
}
