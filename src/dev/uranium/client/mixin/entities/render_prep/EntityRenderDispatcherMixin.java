package dev.uranium.client.mixin.entities.render_prep;

import com.google.common.collect.ImmutableMap;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.entity.FastEntityRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
	@Shadow
	private Map<EntityType<?>, EntityRenderer<?, ?>> renderers;

	@WrapOperation(
			method = {
					"getRenderer(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/client/renderer/entity/EntityRenderer;",
					"getRenderer(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;)Lnet/minecraft/client/renderer/entity/EntityRenderer;"
			},
			at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;")
	)
	private Object uranium$fastRendererLookup(Map<?, ?> map, Object key, Operation<Object> original) {
		if (map == this.renderers && map instanceof ImmutableMap<?, ?> && key instanceof FastEntityRenderer cached) {
			if (cached.uranium$renderersMap() == map) {
				return cached.uranium$cachedRenderer();
			}

			Object renderer = original.call(map, key);
			cached.uranium$cacheRenderer(map, (EntityRenderer<?, ?>) renderer);
			return renderer;
		}

		return original.call(map, key);
	}
}
