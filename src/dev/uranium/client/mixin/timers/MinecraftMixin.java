package dev.uranium.client.mixin.timers;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.uranium.client.timer.PassTimers;
import net.minecraft.client.Minecraft;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
   @ModifyReturnValue(method = "constructProfiler", at = @At("RETURN"))
   private ProfilerFiller uranium$listen(ProfilerFiller filler) {
      return PassTimers.listen(filler);
   }

   @Inject(
      method = "renderFrame",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/renderpearl/api/device/GpuSurface;blitFromTexture(Lcom/mojang/renderpearl/api/commands/CommandEncoder;Lcom/mojang/renderpearl/api/textures/GpuTextureView;)V"
      )
   )
   private void uranium$lastCopy(CallbackInfo ci) {
      PassTimers.lastCopy();
   }

   @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V"))
   private void uranium$endFrame(CallbackInfo ci) {
      PassTimers.beforeSubmit();
   }

   @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V", shift = Shift.AFTER))
   private void uranium$nextFrame(CallbackInfo ci) {
      PassTimers.afterSubmit();
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void uranium$writeTimers(CallbackInfo ci) {
      PassTimers.close();
   }
}
