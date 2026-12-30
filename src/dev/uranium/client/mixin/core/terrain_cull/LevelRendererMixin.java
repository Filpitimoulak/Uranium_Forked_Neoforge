package dev.uranium.client.mixin.core.terrain_cull;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.uranium.client.terrain.TerrainGpuCuller;
import dev.uranium.client.timer.PassTimers;
import dev.uranium.client.vulkan.ComputePipeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
   @Shadow
   @Final
   private LevelRenderState levelRenderState;
   @Unique
   private @Nullable ChunkSectionsToRender uranium$lastChunks;

   @ModifyReturnValue(method = "prepareChunkRendersIndirect", at = @At("RETURN"))
   private ChunkSectionsToRender uranium$captureChunks(ChunkSectionsToRender chunks) {
      this.uranium$lastChunks = chunks;
      return chunks;
   }

   @Inject(method = "prepareTranslucents", at = @At("HEAD"))
   private void uranium$prepareTerrainGpuCull(CallbackInfo ci) {
      if (PassTimers.ON) {
         PassTimers.enterTerrainSearch();
      }

      TerrainGpuCuller.prepare(this.uranium$lastChunks, this.levelRenderState.cameraRenderState, Minecraft.getInstance().level);

      if (PassTimers.ON) {
         PassTimers.leave();
      }
   }

   @Inject(method = "resetLevelRenderData", at = @At("HEAD"))
   private void uranium$forgetTerrainGpuCull(CallbackInfo ci) {
      this.uranium$lastChunks = null;
      TerrainGpuCuller.forget();
   }

   @Inject(method = "close", at = @At("TAIL"))
   private void uranium$forgetPrograms(CallbackInfo ci) {
      ComputePipeline.forgetAll();
   }
}
