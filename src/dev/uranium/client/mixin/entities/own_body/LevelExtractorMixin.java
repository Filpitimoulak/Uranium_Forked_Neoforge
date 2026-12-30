package dev.uranium.client.mixin.entities.own_body;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.client.entity.OwnBody;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
   /** Only this one question. Whether it is in the picture, asleep or a spectator is asked as always. */
   @ModifyExpressionValue(
      method = "isEntityVisible",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;isSectionCompiledAndVisible(Lnet/minecraft/core/BlockPos;J)Z")
   )
   private boolean uranium$ownBody(boolean isBuilt, @Local(argsOnly = true) Entity entity) {
      return isBuilt || OwnBody.is(entity);
   }
}
