package dev.uranium.client.mixin.timers;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import dev.uranium.client.timer.PassTimers;
import java.nio.ByteBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only where the call reaches the card, behind the game's own checks. */
@Mixin(FrontendCommandEncoder.class)
abstract class FrontendCommandEncoderMixin implements CommandEncoder {
   private static final String BACKEND = "Lcom/mojang/renderpearl/backend/api/CommandEncoderBackend;";

   @Inject(
      method = "createRenderPass(Lcom/mojang/renderpearl/api/commands/RenderPassDescriptor;)Lcom/mojang/renderpearl/api/commands/RenderPass;",
      at = @At(value = "NEW", target = "com/mojang/renderpearl/frontend/FrontendRenderPass")
   )
   private void uranium$beginPass(RenderPassDescriptor descriptor, CallbackInfoReturnable<RenderPass> cir) {
      PassTimers.beginPass(this, descriptor.label().get());
   }

   @Inject(method = "submitRenderPass", at = @At("RETURN"))
   private void uranium$endPass(CallbackInfo ci) {
      PassTimers.endPass();
   }

   @Inject(method = {"clearColorTexture", "clearColorAndDepthTextures", "clearDepthTexture", "clearStencilTexture"}, at = @At("HEAD"))
   private void uranium$clear(CallbackInfo ci) {
      PassTimers.clear(this);
   }

   @Inject(method = "writeToBuffer", at = @At(value = "INVOKE", target = BACKEND + "writeToBuffer(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Ljava/nio/ByteBuffer;)V"))
   private void uranium$writeToBuffer(GpuBufferSlice destination, ByteBuffer data, CallbackInfo ci) {
      PassTimers.upload(this, data.remaining());
   }

   @Inject(
      method = "copyToBuffer",
      at = @At(
         value = "INVOKE",
         target = BACKEND + "copyToBuffer(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;)V"
      )
   )
   private void uranium$copyToBuffer(GpuBufferSlice source, GpuBufferSlice target, CallbackInfo ci) {
      PassTimers.upload(this, source.length());
   }

   @Inject(
      method = "writeToTexture",
      at = @At(value = "INVOKE", target = BACKEND + "writeToTexture(Lcom/mojang/renderpearl/api/textures/GpuTexture;Ljava/nio/ByteBuffer;IIIIII)V")
   )
   private void uranium$writeToTexture(
      GpuTexture destination, ByteBuffer source, int mipLevel, int depthOrLayer, int destX, int destY, int width, int height, CallbackInfo ci
   ) {
      PassTimers.upload(this, (long)width * height * destination.getFormat().blockSize());
   }

   @Inject(
      method = "copyBufferToTexture",
      at = @At(
         value = "INVOKE",
         target = BACKEND + "copyBufferToTexture(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;IIIILcom/mojang/renderpearl/api/textures/GpuTexture;IIIIII)V"
      )
   )
   private void uranium$copyBufferToTexture(
      GpuBufferSlice source,
      int sourceX,
      int sourceY,
      int sourceWidth,
      int sourceHeight,
      GpuTexture destination,
      int destinationX,
      int destinationY,
      int copyWidth,
      int copyHeight,
      int mipLevel,
      int arrayLayer,
      CallbackInfo ci
   ) {
      PassTimers.upload(this, (long)copyWidth * copyHeight * destination.getFormat().blockSize());
   }

   @Inject(method = {"copyTextureToBuffer*", "copyTextureToTexture"}, at = @At("HEAD"))
   private void uranium$copy(CallbackInfo ci) {
      PassTimers.copy(this);
   }
}
