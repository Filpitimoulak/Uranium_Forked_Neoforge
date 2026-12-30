package dev.uranium.client.mixin.entities.section_clock;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** A section only gets more visible with time. What was visible enough at an earlier look at the clock is so now, and the clock needn't be asked. */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
   @Unique
   private long uranium$clock = Long.MIN_VALUE;

   @WrapOperation(method = "isSectionCompiledAndVisible", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;getMillis()J"))
   private long uranium$earlierLook(
      Operation<Long> original, @Local(argsOnly = true) long fadeDuration, @Local SectionRenderDispatcher.RenderSection section
   ) {
      long before = this.uranium$clock;
      if (before != Long.MIN_VALUE && section.getVisibility(before, fadeDuration) >= 0.3F) {
         return before;
      }

      long now = original.call();
      this.uranium$clock = now;
      return now;
   }
}
