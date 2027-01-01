package dev.uranium.client.mixin.entities.asked_names;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.entity.LateName;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge asks the other mods in every frame, for every mob, whether its name is shown. It puts the name together for that first: the team, its colours and
 * what the name says when the mouse is on it. Almost no mob shows one. Every mod is still asked for every mob, only the name is put together when somebody
 * wants to have it, see CanRenderMixin. A mod that changes something in the middle of that method itself would get the stand-in, so then this is switched off.
 */
@StandsInFor(middleOf = "net.minecraft.client.renderer.entity.EntityRenderer.extractNameTags")
@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin<T extends Entity, S extends EntityRenderState> {
   @WrapOperation(
      method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getNameTag(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/network/chat/Component;"
      )
   )
   private Component uranium$notYet(EntityRenderer<T, S> renderer, T entity, Operation<Component> original) {
      return LateName.NOT_YET;
   }
}
