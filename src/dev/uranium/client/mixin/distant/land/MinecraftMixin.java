package dev.uranium.client.mixin.distant.land;

import dev.uranium.client.distant.DistantLand;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "renderFrame", at = @At("TAIL"))
	private void uranium$prepareDistantLand(CallbackInfo ci) {
		DistantLand.afterFrame();
	}
}
