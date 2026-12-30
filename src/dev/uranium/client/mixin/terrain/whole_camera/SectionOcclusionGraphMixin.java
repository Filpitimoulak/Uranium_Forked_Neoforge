package dev.uranium.client.mixin.terrain.whole_camera;

import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The search for what is in view runs on another thread and reads the camera when it gets there. By then the next frame may be under way, and that one sets
 * the camera to the player's eyes first and only then to where it belongs. A search that began at the eyes of a player far away found nothing, and nobody
 * searched again, because the camera had not moved. So it gets a copy.
 */
@Mixin(SectionOcclusionGraph.class)
abstract class SectionOcclusionGraphMixin {
   @ModifyArg(
      method = "update",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/SectionOcclusionGraph;scheduleFullUpdate(Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"
      )
   )
   private CameraRenderState uranium$asItIsNow(CameraRenderState camera) {
      return uranium$copy(camera);
   }

   /** What doesn't change behind the search's back. The rest is what it was before: the game's own objects. */
   @Unique
   private static CameraRenderState uranium$copy(CameraRenderState camera) {
      CameraRenderState copy = new CameraRenderState();
      copy.blockPos = camera.blockPos.immutable();
      copy.pos = camera.pos;
      copy.xRot = camera.xRot;
      copy.yRot = camera.yRot;
      copy.initialized = camera.initialized;
      copy.isPanoramicMode = camera.isPanoramicMode;
      copy.isFrustumCaptured = camera.isFrustumCaptured;
      copy.isFirstPerson = camera.isFirstPerson;
      copy.smartCull = camera.smartCull;
      copy.orientation = camera.orientation;
      copy.cameraEntityPartialTicks = camera.cameraEntityPartialTicks;
      copy.cullFrustum = camera.cullFrustum;
      copy.fogType = camera.fogType;
      copy.fogData = camera.fogData;
      copy.hudFov = camera.hudFov;
      copy.depthFar = camera.depthFar;
      copy.projectionMatrix = camera.projectionMatrix;
      copy.viewRotationMatrix = camera.viewRotationMatrix;
      copy.entityRenderState = camera.entityRenderState;
      return copy;
   }
}
