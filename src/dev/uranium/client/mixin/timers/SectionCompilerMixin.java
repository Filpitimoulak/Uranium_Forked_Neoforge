package dev.uranium.client.mixin.timers;

import dev.uranium.loader.Loader;

import dev.uranium.client.timer.PassTimers;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SectionCompiler.class)
abstract class SectionCompilerMixin {
   @Inject(method = Loader.SECTION_COMPILE, at = @At("HEAD"))
   private void uranium$count(CallbackInfoReturnable<SectionCompiler.Results> cir) {
      PassTimers.sectionBuilt();
   }
}
