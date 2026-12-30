package dev.uranium.client.mixin.entities.own_body;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.client.entity.OwnBody;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin<T extends Entity> {
   @ModifyReturnValue(method = "getPackedLightCoords", at = @At("RETURN"))
   private int uranium$lightOfOwnBody(int light, @Local(argsOnly = true) T entity) {
      return OwnBody.light(entity, BlockPos.containing(entity.getLightProbePosition(1.0F)), light);
   }
}
