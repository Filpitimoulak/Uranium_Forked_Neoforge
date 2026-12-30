package dev.uranium.client.mixin.terrain.next_chunk;

import dev.uranium.client.terrain.SectionGrid;
import net.minecraft.client.RotatingSectionStorage;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RotatingSectionStorage.class)
abstract class RotatingSectionStorageMixin<T extends RotatingSectionStorage.Value> {
	@Shadow
	@Final
	private RotatingSectionStorage.Node<T>[] nodes;
	@Shadow
	@Final
	private int radius;
	@Shadow
	@Final
	private int minY;
	@Shadow
	@Final
	private int sectionGridSizeY;
	@Shadow
	private SectionPos centerSectionPos;

	/** Whether every section has been given its place once. New ones start out somewhere else. */
	@Unique
	private boolean uranium$placed;

	@Inject(method = "repositionCenter", at = @At("HEAD"), cancellable = true)
	private void uranium$moveOnlyWhatChanges(SectionPos to, CallbackInfoReturnable<Boolean> cir) {
		if (this.uranium$placed && !to.equals(this.centerSectionPos)) {
			SectionGrid.move(this.nodes, this.centerSectionPos, to, this.radius, this.minY, this.sectionGridSizeY);
			this.centerSectionPos = to;
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "repositionCenter", at = @At("RETURN"))
	private void uranium$nowInPlace(SectionPos to, CallbackInfoReturnable<Boolean> cir) {
		this.uranium$placed = true;
	}
}
