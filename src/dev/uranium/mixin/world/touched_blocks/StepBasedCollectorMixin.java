package dev.uranium.mixin.world.touched_blocks;

import net.minecraft.world.entity.InsideBlockEffectApplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game looks through ten lists for every entity in every tick. They are nearly always empty. */
@Mixin(InsideBlockEffectApplier.StepBasedCollector.class)
abstract class StepBasedCollectorMixin {
	@Unique
	private boolean uranium$anything;

	@Inject(method = {"apply", "runBefore", "runAfter"}, at = @At("HEAD"))
	private void uranium$note(CallbackInfo ci) {
		this.uranium$anything = true;
	}

	@Inject(method = "flushStep", at = @At("HEAD"), cancellable = true)
	private void uranium$onlyIfThereIsAnything(CallbackInfo ci) {
		if (!this.uranium$anything) {
			ci.cancel();
		}

		this.uranium$anything = false;
	}
}
