package dev.uranium.client.mixin.entities.asked_names;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityRenderer.class)
public interface EntityRendererInvoker {
   /** The renderer's own answer, also when a mod's renderer gives another one than the game's. */
   @Invoker("getNameTag")
   @Nullable Component uranium$getNameTag(Entity entity);
}
