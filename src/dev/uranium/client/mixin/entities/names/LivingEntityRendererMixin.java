package dev.uranium.client.mixin.entities.names;

import dev.uranium.client.entity.MobNames;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@StandsInFor("net.minecraft.client.renderer.entity.EntityRenderer.extractNameTags")
@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState> extends EntityRenderer<T, S> {
   private LivingEntityRendererMixin(EntityRendererProvider.Context context) {
      super(context);
   }

   /** How far away names can be read only matters for a mob that shows one. All that is left for the others is the distance. */
   @Inject(method = "extractNameTags", at = @At("HEAD"), cancellable = true)
   private void uranium$hasNoName(T entity, S state, float partialTicks, CallbackInfo ci) {
      if (MobNames.on && this.entityRenderDispatcher.camera != null) {
         double distance = this.entityRenderDispatcher.distanceToSqr(entity);
         if (!this.shouldShowName(entity, distance)) {
            state.distanceToCameraSq = distance;
            ci.cancel();
         }
      }
   }
}
