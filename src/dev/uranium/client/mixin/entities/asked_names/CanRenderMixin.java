package dev.uranium.client.mixin.entities.asked_names;

import dev.uranium.client.entity.LateName;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Puts the name together that EntityRendererMixin has left out, the first time a mod or the game reads it. */
@Mixin(RenderNameTagEvent.CanRender.class)
abstract class CanRenderMixin extends RenderNameTagEvent {
   @Shadow
   @Final
   private Entity entity;
   @Shadow
   @Final
   @Mutable
   private @Nullable Component originalContent;
   @Shadow
   private @Nullable Component content;

   private CanRenderMixin(EntityRenderState state, EntityRenderer<?, ?> renderer, float partialTick) {
      super(state, renderer, partialTick);
   }

   @Inject(method = {"getOriginalContent", "getContent"}, at = @At("HEAD"))
   private void uranium$putTogether(CallbackInfoReturnable<Component> cir) {
      if (this.originalContent == LateName.NOT_YET) {
         this.originalContent = ((EntityRendererInvoker)this.getEntityRenderer()).uranium$getNameTag(this.entity);
         // A mod may already have set another one without looking at this.
         if (this.content == LateName.NOT_YET) {
            this.content = this.originalContent;
         }
      }
   }
}
