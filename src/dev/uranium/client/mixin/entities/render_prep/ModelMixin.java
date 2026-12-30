package dev.uranium.client.mixin.entities.render_prep;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.uranium.compat.StandsInFor;
import java.util.List;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Model.class)
@StandsInFor("net.minecraft.client.model.Model.resetPose")
abstract class ModelMixin {
   @Shadow
   @Final
   private List<ModelPart> allParts;
   @Unique
   private ModelPart[] uranium$parts;

   @Inject(method = "<init>", at = @At("TAIL"))
   private void uranium$cacheParts(CallbackInfo ci) {
      this.uranium$parts = this.allParts.toArray(ModelPart[]::new);
   }

   @WrapMethod(method = "resetPose")
   private void uranium$fastResetPose(Operation<Void> original) {
      ModelPart[] parts = this.uranium$parts;
      if (parts == null) {
         original.call(new Object[0]);
      } else {
         int i = 0;

         for (int count = parts.length; i < count; i++) {
            parts[i].resetPose();
         }
      }
   }
}
