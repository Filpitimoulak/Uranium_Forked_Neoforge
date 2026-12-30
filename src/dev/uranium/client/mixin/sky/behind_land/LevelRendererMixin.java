package dev.uranium.client.mixin.sky.behind_land;

import com.mojang.renderpearl.api.commands.RenderPass;
import dev.uranium.client.distant.DistantLand;
import dev.uranium.client.sky.SkyBehindLand;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender.ImprovedFogTextures;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher.PreparedFrame;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
   @Inject(
      method = "executeSolid",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/textures/GpuSampler;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$ImprovedFogTextures;ZZ)V",
         shift = Shift.AFTER
      )
   )
   private void uranium$drawSky(
      ChunkSectionsToRender chunks, @Nullable ImprovedFogTextures fog, PreparedFrame features, RenderPass pass, boolean hasWaterMask, CallbackInfo ci
   ) {
      // Distant land is drawn at the same moment and asks for the sky itself, see DistantLand.skyBefore.
      if (!DistantLand.isShown()) {
         SkyBehindLand.drawNow(pass);
      }
   }
}
