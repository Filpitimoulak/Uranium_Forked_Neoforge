package dev.uranium.client.mixin.view.zoom;

import dev.uranium.client.view.Zoom;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Options.class)
abstract class OptionsMixin {
	@Shadow
	@Final
	@Mutable
	public KeyMapping[] keyMappings;

	/** Before the keys that the player has chosen are read. */
	@Inject(method = "load()V", at = @At("HEAD"))
	private void uranium$addKey(CallbackInfo info) {
		this.keyMappings = Zoom.with(this.keyMappings);
	}
}
