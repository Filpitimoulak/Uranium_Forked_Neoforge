package dev.uranium.client.mixin.distant.land;

import dev.uranium.client.distant.DistantLand;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cleans up stored explored distant land when a singleplayer world is deleted. */
@Mixin(LevelStorageSource.LevelStorageAccess.class)
abstract class LevelStorageAccessMixin {
	@Shadow
	@Final
	private LevelStorageSource.LevelDirectory levelDirectory;

	@Inject(method = "deleteLevel", at = @At("RETURN"))
	private void uranium$deleteStoredDistantLand(CallbackInfo ci) {
		DistantLand.deleteWorld(this.levelDirectory.path());
	}
}
