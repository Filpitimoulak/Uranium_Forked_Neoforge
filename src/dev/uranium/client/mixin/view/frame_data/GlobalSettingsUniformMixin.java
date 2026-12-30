package dev.uranium.client.mixin.view.frame_data;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import dev.uranium.client.vulkan.FrameUniform;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GlobalSettingsUniform.class)
abstract class GlobalSettingsUniformMixin {
   @Unique
   private final FrameUniform uranium$inPlace = new FrameUniform("Global Settings UBO, written in place");
   @Unique
   private @Nullable GpuBuffer uranium$written;

   @WrapOperation(
      method = "update",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;writeToBuffer(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Ljava/nio/ByteBuffer;)V"
      )
   )
   private void uranium$write(CommandEncoder encoder, GpuBufferSlice target, ByteBuffer data, Operation<Void> original) {
      this.uranium$written = this.uranium$inPlace.write(data);
      if (this.uranium$written == null) {
         original.call(encoder, target, data);
      }
   }

   @ModifyArg(
      method = "update",
      at = @At(
         value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;setGlobalSettingsUniform(Lcom/mojang/renderpearl/api/buffers/GpuBuffer;)V"
      )
   )
   private GpuBuffer uranium$use(GpuBuffer buffer) {
      return this.uranium$written != null ? this.uranium$written : buffer;
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void uranium$close(CallbackInfo ci) {
      this.uranium$inPlace.close();
   }
}
