package dev.uranium.client.entity;

import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRenderer;
import org.jspecify.annotations.Nullable;

/**
 * Caches the active {@link EntityRenderer} directly on an {@link net.minecraft.world.entity.EntityType}, keyed by the
 * immutable map instance held by {@link net.minecraft.client.renderer.entity.EntityRenderDispatcher}. Whenever resources
 * reload or a mod swaps the map, the identity check misses and refreshes automatically.
 */
public interface FastEntityRenderer {
	@Nullable Map<?, ?> uranium$renderersMap();

	@Nullable EntityRenderer<?, ?> uranium$cachedRenderer();

	void uranium$cacheRenderer(Map<?, ?> map, @Nullable EntityRenderer<?, ?> renderer);
}
