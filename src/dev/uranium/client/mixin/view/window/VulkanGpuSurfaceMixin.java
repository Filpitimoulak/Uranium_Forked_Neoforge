package dev.uranium.client.mixin.view.window;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.api.device.SurfaceException;
import com.mojang.renderpearl.api.device.GpuSurface.Configuration;
import com.mojang.renderpearl.api.device.GpuSurface.PresentMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.api.CommandEncoderBackend;
import com.mojang.renderpearl.backend.api.GpuSurfaceBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSurface;
import dev.uranium.client.window.Handover;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanGpuSurface.class)
abstract class VulkanGpuSurfaceMixin implements GpuSurfaceBackend {
   @Shadow
   private @Nullable SurfaceException eatenException;
   @Unique
   private boolean uranium$screenSetsPace;
   @Unique
   private boolean uranium$asksLater;
   @Unique
   private boolean uranium$hasNoImage;

   @Inject(method = "configure", at = @At("HEAD"))
   private void uranium$noticeMode(Configuration config, CallbackInfo ci) {
      Handover.WINDOW.finish();
      this.uranium$screenSetsPace = config.presentMode() == PresentMode.FIFO || config.presentMode() == PresentMode.FIFO_RELAXED;
   }

   @Inject(method = "configure", at = @At("RETURN"))
   private void uranium$forgetOldSwapchain(Configuration config, CallbackInfo ci) {
      this.eatenException = null;
   }

   @WrapMethod(method = "acquireNextTexture")
   private void uranium$askLater(Operation<Void> original) {
      if (Handover.WINDOW.isBusy()) {
         this.uranium$asksLater = true;
      } else {
         original.call(new Object[0]);
      }
   }

   @WrapMethod(method = "blitFromTexture")
   private void uranium$askNow(CommandEncoderBackend encoder, GpuTextureView texture, Operation<Void> original) {
      Handover.WINDOW.finish();
      if (this.uranium$asksLater) {
         this.uranium$asksLater = false;

         try {
            this.acquireNextTexture();
         } catch (SurfaceException e) {
            this.eatenException = e;
            this.uranium$hasNoImage = true;
            return;
         }
      }

      original.call(new Object[]{encoder, texture});
   }

   @WrapMethod(method = "present")
   private void uranium$presentMeanwhile(Operation<Void> original) {
      if (this.uranium$hasNoImage) {
         this.uranium$hasNoImage = false;
      } else if (this.uranium$screenSetsPace) {
         original.call(new Object[0]);
      } else {
         Operation var2 = original;
         Handover.WINDOW.give(() -> var2.call(new Object[0]));
      }
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void uranium$waitForLastPicture(CallbackInfo ci) {
      Handover.WINDOW.finish();
   }
}
