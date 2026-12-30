package dev.uranium.client.mixin.terrain.draw_lists;

import dev.uranium.client.terrain.SectionDrawCache;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Both places where a section gets another mesh. Written down only when everything about it is in place, no matter which thread does it. */
@Mixin(RenderSection.class)
abstract class RenderSectionMixin {
	@Inject(method = "setSectionMesh", at = @At("HEAD"))
	private void uranium$beforeNewMesh(SectionMesh mesh, CallbackInfoReturnable<?> cir) {
		SectionDrawCache.belongsTo(mesh, this);
	}

	@Inject(method = "setSectionMesh", at = @At("RETURN"))
	private void uranium$onNewMesh(CallbackInfoReturnable<?> cir) {
		SectionDrawCache.changed(this);
	}

	@Inject(method = "reset", at = @At("RETURN"))
	private void uranium$onReset(CallbackInfo ci) {
		SectionDrawCache.changed(this);
	}
}
