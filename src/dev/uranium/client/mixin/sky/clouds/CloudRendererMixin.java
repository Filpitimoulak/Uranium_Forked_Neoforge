package dev.uranium.client.mixin.sky.clouds;

import dev.uranium.client.sky.CloudFaces;
import dev.uranium.compat.StandsInFor;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.CloudRenderer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@StandsInFor({
		"net.minecraft.client.renderer.CloudRenderer.tryBuildCell",
		"net.minecraft.client.renderer.CloudRenderer.buildFlatCell",
		"net.minecraft.client.renderer.CloudRenderer.buildExtrudedCell",
		"net.minecraft.client.renderer.CloudRenderer.encodeFace"
})
@Mixin(CloudRenderer.class)
abstract class CloudRendererMixin {
	@Shadow
	private CloudRenderer.@Nullable TextureData texture;

	@Unique
	private final CloudFaces uranium$faces = new CloudFaces();

	@Inject(method = "buildMesh", at = @At("HEAD"), cancellable = true)
	private void uranium$listFaces(CloudRenderer.RelativeCameraPos camera, ByteBuffer target, int centerX, int centerZ, boolean extrude, int radius, CallbackInfo ci) {
		CloudRenderer.TextureData texture = this.texture;
		if (texture != null) {
			CloudFaces.Camera from = switch (camera) {
				case ABOVE_CLOUDS -> CloudFaces.Camera.ABOVE;
				case INSIDE_CLOUDS -> CloudFaces.Camera.INSIDE;
				case BELOW_CLOUDS -> CloudFaces.Camera.BELOW;
			};
			this.uranium$faces.list(texture.cells(), texture.width(), texture.height(), centerX, centerZ, radius, from, !extrude, target);
			ci.cancel();
		}
	}
}
