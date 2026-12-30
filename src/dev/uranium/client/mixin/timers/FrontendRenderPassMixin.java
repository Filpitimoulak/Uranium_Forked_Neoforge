package dev.uranium.client.mixin.timers;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.frontend.FrontendRenderPass;
import dev.uranium.client.timer.PassTimers;
import java.nio.IntBuffer;
import java.util.Collection;
import java.util.function.Supplier;
import org.lwjgl.PointerBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FrontendRenderPass.class)
abstract class FrontendRenderPassMixin implements RenderPass {
   @Inject(method = "pushDebugGroup", at = @At("RETURN"))
   private void uranium$beginGroup(Supplier<String> label, CallbackInfo ci) {
      PassTimers.beginGroup(label.get());
   }

   @Inject(method = "popDebugGroup", at = @At("RETURN"))
   private void uranium$endGroup(CallbackInfo ci) {
      PassTimers.endGroup();
   }

   @Inject(method = "setPipeline", at = @At("HEAD"))
   private void uranium$setPipeline(CompiledRenderPipeline pipeline, CallbackInfo ci) {
      PassTimers.pipeline();
   }

   @Inject(method = "drawIndexed", at = @At("HEAD"))
   private void uranium$drawIndexed(int indexCount, int instanceCount, int firstIndex, int vertexOffset, int firstInstance, CallbackInfo ci) {
      PassTimers.draw(this::writeTimestamp, 1L, 0L, (long)indexCount * instanceCount);
   }

   @Inject(method = "draw", at = @At("HEAD"))
   private void uranium$draw(int vertexCount, int instanceCount, int firstVertex, int firstInstance, CallbackInfo ci) {
      PassTimers.draw(this::writeTimestamp, 1L, 0L, (long)vertexCount * instanceCount);
   }

   @Inject(method = {"multiDrawIndexed(Ljava/nio/IntBuffer;III)V", "multiDraw(Ljava/nio/IntBuffer;III)V"}, at = @At("HEAD"))
   private void uranium$multiDraw(IntBuffer parameters, int instanceCount, int firstInstance, int drawCount, CallbackInfo ci) {
      PassTimers.draw(this::writeTimestamp, drawCount, 0L, 0L);
   }

   @Inject(method = "multiDrawIndexed(Lorg/lwjgl/PointerBuffer;Ljava/nio/IntBuffer;Ljava/nio/IntBuffer;I)V", at = @At("HEAD"))
   private void uranium$multiDrawIndexed(PointerBuffer first, IntBuffer counts, IntBuffer offsets, int drawCount, CallbackInfo ci) {
      PassTimers.draw(this::writeTimestamp, drawCount, 0L, 0L);
   }

   @Inject(method = "multiDraw(Ljava/nio/IntBuffer;Ljava/nio/IntBuffer;I)V", at = @At("HEAD"))
   private void uranium$multiDraw(IntBuffer first, IntBuffer counts, int drawCount, CallbackInfo ci) {
      PassTimers.draw(this::writeTimestamp, drawCount, 0L, 0L);
   }

   @Inject(method = {"drawIndexedIndirect", "drawIndirect"}, at = @At("HEAD"))
   private void uranium$drawIndirect(GpuBufferSlice commands, int drawCount, CallbackInfo ci) {
      PassTimers.draw(this::writeTimestamp, 1L, drawCount, 0L);
   }

   @Inject(method = "drawMultipleIndexed", at = @At("HEAD"))
   private void uranium$drawMultiple(Collection<Draw<?>> draws, Collection<String> uniforms, Object argument, CallbackInfo ci) {
      long indices = 0L;

      for (Draw<?> draw : draws) {
         indices += draw.indexCount();
      }

      PassTimers.draw(this::writeTimestamp, draws.size(), 0L, indices);
   }
}
