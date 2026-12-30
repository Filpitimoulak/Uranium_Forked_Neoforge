package dev.uranium.client.mixin.entities.names;

import dev.uranium.client.entity.MobNames;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MobRenderer.class)
abstract class MobRendererMixin<T extends Mob, S extends LivingEntityRenderState> extends EntityRenderer<T, S> {
   private MobRendererMixin(EntityRendererProvider.Context context) {
      super(context);
   }

   /** The game needs both a yes from the teams and one of these two. These are much faster to ask, so they come first. */
   @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true)
   private void uranium$askTheMobFirst(T entity, double distance, CallbackInfoReturnable<Boolean> cir) {
      if (MobNames.on && !entity.shouldShowName() && !(entity.hasCustomName() && entity == this.entityRenderDispatcher.crosshairPickEntity)) {
         cir.setReturnValue(false);
      }
   }
}
