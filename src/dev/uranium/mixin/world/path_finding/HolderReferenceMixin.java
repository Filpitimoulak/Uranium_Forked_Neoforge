package dev.uranium.mixin.world.path_finding;

import dev.uranium.world.PathKinds;
import net.minecraft.core.Holder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Holder.Reference.class)
abstract class HolderReferenceMixin {
   @Inject(method = "bindTags", at = @At("RETURN"))
   private void uranium$askAnew(CallbackInfo ci) {
      PathKinds.tagsChange();
   }
}
