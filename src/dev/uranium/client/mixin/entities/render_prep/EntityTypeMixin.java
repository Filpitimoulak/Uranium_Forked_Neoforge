package dev.uranium.client.mixin.entities.render_prep;

import dev.uranium.client.entity.FastEntityRenderer;
import java.lang.ref.WeakReference;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityType.class)
abstract class EntityTypeMixin implements FastEntityRenderer {
   @Unique
   private @Nullable WeakReference<Map<?, ?>> uranium$renderersMap;
   @Unique
   private @Nullable WeakReference<EntityRenderer<?, ?>> uranium$cachedRenderer;

   @Override
   public @Nullable Map<?, ?> uranium$renderersMap() {
      return this.uranium$renderersMap == null ? null : this.uranium$renderersMap.get();
   }

   @Override
   public @Nullable EntityRenderer<?, ?> uranium$cachedRenderer() {
      return this.uranium$cachedRenderer == null ? null : this.uranium$cachedRenderer.get();
   }

   @Override
   public void uranium$cacheRenderer(Map<?, ?> map, @Nullable EntityRenderer<?, ?> renderer) {
      this.uranium$renderersMap = new WeakReference<>(map);
      this.uranium$cachedRenderer = new WeakReference<>(renderer);
   }
}
