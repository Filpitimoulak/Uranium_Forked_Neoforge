package dev.uranium.mixin.distant.land;

import dev.uranium.distant.MadeWorld;
import net.minecraft.world.entity.variant.SpawnContext;
import net.minecraft.world.entity.variant.StructureCheck;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StructureCheck.class)
abstract class StructureCheckMixin {
   @Inject(method = "test(Lnet/minecraft/world/entity/variant/SpawnContext;)Z", at = @At("HEAD"), cancellable = true)
   private void uranium$leaveServerAlone(SpawnContext context, CallbackInfoReturnable<Boolean> cir) {
      if (context.level() instanceof MadeWorld) {
         cir.setReturnValue(false);
      }
   }
}
