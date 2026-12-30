package dev.uranium.client.mixin.distant.land;

import com.mojang.renderpearl.api.commands.RenderPass;
import dev.uranium.client.distant.DistantLand;
import dev.uranium.client.sky.SkyBehindLand;
import dev.uranium.client.timer.PassTimers;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender.ImprovedFogTextures;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher.PreparedFrame;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
   @Shadow
   @Final
   private ObjectArrayList<RenderSection> visibleSections;
   @Shadow
   @Final
   private LevelRenderState levelRenderState;
   @Shadow
   @Final
   private OptionsRenderState optionsRenderState;
   @Shadow
   private @Nullable ViewArea viewArea;

   @Inject(method = "prepareTranslucents", at = @At("HEAD"))
   private void uranium$prepareLand(CallbackInfo ci) {
      if (PassTimers.ON) {
         PassTimers.enterFarLand();
      }

      DistantLand.prepare(this.viewArea, this.visibleSections, this.levelRenderState.cameraRenderState, this.optionsRenderState.renderDistance);

      if (PassTimers.ON) {
         PassTimers.leave();
      }
   }

   @Inject(
      method = "executeSolid",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/textures/GpuSampler;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$ImprovedFogTextures;ZZ)V",
         shift = Shift.AFTER
      )
   )
   private void uranium$drawLand(
      ChunkSectionsToRender chunks, @Nullable ImprovedFogTextures fog, PreparedFrame features, RenderPass pass, boolean hasWaterMask, CallbackInfo ci
   ) {
      DistantLand.draw(pass, fog);
      // Without clear water in sight nobody has asked for it yet.
      SkyBehindLand.drawNow(pass);
   }

   // As high as the game makes the border itself: Camera.update without the far plane of the land.
   @ModifyArg(
      method = "prepareTranslucents",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/WorldBorderRenderer;prepare(Lnet/minecraft/client/renderer/state/level/WorldBorderRenderState;Lnet/minecraft/world/phys/Vec3;DD)V"
      ),
      index = 3
   )
   private double uranium$keepBorder(double depthFar) {
      return Math.min(depthFar, Math.max(this.optionsRenderState.renderDistance * 64, this.optionsRenderState.cloudRange * 16));
   }

   @Inject(method = "resetLevelRenderData", at = @At("HEAD"))
   private void uranium$forgetLand(CallbackInfo ci) {
      DistantLand.close();
   }
}
