package dev.uranium.client.mixin.view.report_key;

import dev.uranium.client.report.ReportKey;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
   @Inject(method = "renderFrame", at = @At("RETURN"))
   private void uranium$report(CallbackInfo ci) {
      ReportKey.afterFrame();
   }
}
