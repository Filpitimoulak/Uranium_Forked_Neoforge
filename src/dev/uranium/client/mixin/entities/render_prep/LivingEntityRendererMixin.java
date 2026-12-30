package dev.uranium.client.mixin.entities.render_prep;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.entity.EntityLayerChecks;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin<S extends LivingEntityRenderState, M extends EntityModel<? super S>> {
   @Shadow
   @Final
   protected List<RenderLayer<S, M>> layers;
   @Unique
   private int uranium$classifiedSize = -1;
   @Unique
   private int uranium$poseMode = 1;

   @WrapOperation(
      method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Ljava/lang/Object;)V")
   )
   private void uranium$skipUnusedLayerAnim(EntityModel<?> model, Object state, Operation<Void> original) {
      if (state instanceof LivingEntityRenderState living) {
         int size = this.layers.size();
         if (size != this.uranium$classifiedSize) {
            this.uranium$poseMode = EntityLayerChecks.classify(this.layers);
            this.uranium$classifiedSize = size;
         }

         if (EntityLayerChecks.needsPose(this.uranium$poseMode, living)) {
            original.call(new Object[]{model, state});
         }
      } else {
         original.call(new Object[]{model, state});
      }
   }
}
