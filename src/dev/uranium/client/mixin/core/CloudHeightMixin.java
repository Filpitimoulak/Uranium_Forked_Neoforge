package dev.uranium.client.mixin.core;

import dev.uranium.client.sky.CloudHeight;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
abstract class CloudHeightMixin {
   @Shadow
   @Final
   private LevelRenderState levelRenderState;

   @Inject(
      method = "extract",
      at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/level/LevelRenderState;cloudHeight:F", opcode = Opcodes.PUTFIELD, shift = Shift.AFTER),
      require = 0
   )
   private void uranium$moveClouds(DeltaTracker deltaTracker, Camera camera, float worldPartialTicks, CallbackInfo ci) {
      this.levelRenderState.cloudHeight = CloudHeight.of(this.levelRenderState.cloudHeight);
   }
}
