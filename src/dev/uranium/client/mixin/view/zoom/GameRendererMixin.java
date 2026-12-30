package dev.uranium.client.mixin.view.zoom;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.uranium.client.view.Zoom;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	/** Steps shake the view as much as without zoom, not many times as much. */
	@WrapOperation(
			method = "renderLevel",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V")
	)
	private void uranium$shakeLess(GameRenderer renderer, CameraRenderState camera, PoseStack pose, Operation<Void> original) {
		float bob = camera.entityRenderState.bob;
		camera.entityRenderState.bob = (float) (bob / Zoom.times());
		original.call(renderer, camera, pose);
		camera.entityRenderState.bob = bob;
	}
}
