package dev.uranium.client.mixin.entities.kept_states;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.entity.KeptStates;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelExtractor.class)
@StandsInFor({
      "net.minecraft.client.renderer.entity.EntityRenderDispatcher.extractEntity",
      "net.minecraft.client.renderer.entity.EntityRenderer.createRenderState",
      "net.minecraft.client.renderer.entity.EntityRenderer.extractRenderState",
      "net.minecraft.client.renderer.entity.EntityRenderer.extractNameTags",
      "net.minecraft.client.renderer.entity.EntityRenderer.finalizeRenderState",
      "net.minecraft.client.renderer.entity.LivingEntityRenderer.extractRenderState",
      "net.minecraft.client.renderer.entity.LivingEntityRenderer.extractNameTags",
      "net.minecraft.client.renderer.entity.CowRenderer.extractRenderState",
      "net.minecraft.client.renderer.entity.PigRenderer.extractRenderState",
      "net.minecraft.client.renderer.entity.SheepRenderer.extractRenderState",
      "net.minecraft.client.renderer.entity.ChickenRenderer.extractRenderState",
      "net.minecraft.client.renderer.entity.RabbitRenderer.extractRenderState"
   })
abstract class LevelExtractorMixin {
   /** Inside extractEntity and not around it, so that what other mods do there still happens. */
   @WrapOperation(
      method = "extractEntity",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"
      )
   )
   private EntityRenderState uranium$keepUntilSomethingHappens(
      EntityRenderDispatcher dispatcher, Entity entity, float partialTicks, Operation<EntityRenderState> original
   ) {
      Camera camera = dispatcher.camera;
      if (camera == null) {
         return original.call(dispatcher, entity, partialTicks);
      }

      Vec3 place = camera.position();
      EntityRenderState state = KeptStates.take(entity, partialTicks, dispatcher, place);
      if (state == null) {
         state = original.call(dispatcher, entity, partialTicks);
         KeptStates.keep(entity, state, dispatcher, place);
      }

      return state;
   }
}
