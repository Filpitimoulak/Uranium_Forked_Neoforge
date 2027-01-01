package dev.uranium.client.mixin.entities.small_tables;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.util.context.ContextKey;
import net.neoforged.neoforge.client.renderstate.BaseRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge gives every mob a new table in every frame, for what other mods want to know when it is drawn. It has room for sixteen entries and mostly stays
 * empty. The same kind of table now starts as small as it can be, and grows by itself when a mod puts something in.
 */
@Mixin(BaseRenderState.class)
abstract class BaseRenderStateMixin {
   @WrapOperation(method = "<init>", at = @At(value = "NEW", target = "()Lit/unimi/dsi/fastutil/objects/Reference2ObjectOpenHashMap;"))
   private Reference2ObjectOpenHashMap<ContextKey<?>, Object> uranium$startSmall(Operation<Reference2ObjectOpenHashMap<ContextKey<?>, Object>> original) {
      return new Reference2ObjectOpenHashMap<>(0);
   }
}
