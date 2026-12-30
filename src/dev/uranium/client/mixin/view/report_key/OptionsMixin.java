package dev.uranium.client.mixin.view.report_key;

import dev.uranium.client.report.ReportKey;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Options.class)
abstract class OptionsMixin {
   @Shadow
   @Final
   @Mutable
   public KeyMapping[] keyMappings;

   @Inject(method = "load()V", at = @At("HEAD"))
   private void uranium$addReportKey(CallbackInfo info) {
      this.keyMappings = ReportKey.with(this.keyMappings);
   }
}
