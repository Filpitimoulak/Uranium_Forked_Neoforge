package dev.uranium.mixin.distant.land;

import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.distant.MadeWorld;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StructureTemplate.class)
abstract class StructureTemplateMixin {
   @Inject(method = "placeEntities", at = @At("HEAD"), cancellable = true)
   private void uranium$leaveOutInDistantLand(CallbackInfo ci, @Local(argsOnly = true) ServerLevelAccessor level) {
      if (level instanceof MadeWorld) {
         ci.cancel();
      }
   }
}
