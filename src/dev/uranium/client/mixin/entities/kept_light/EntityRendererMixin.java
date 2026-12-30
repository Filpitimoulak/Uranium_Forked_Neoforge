package dev.uranium.client.mixin.entities.kept_light;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.uranium.client.entity.KeptLight;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Not where the game asks but where it answers. So the state of a mob is made anew in every frame by the game itself, together with everything other
 * mods do there. Only two answers come from memory, and whoever changes how those are found switches this off.
 */
@StandsInFor(
   {
         "net.minecraft.client.renderer.entity.EntityRenderer.getPackedLightCoords",
         "net.minecraft.client.renderer.entity.EntityRenderer.getBlockLightLevel",
         "net.minecraft.client.renderer.entity.EntityRenderer.getSkyLightLevel",
         "net.minecraft.client.renderer.entity.EntityRenderer.extractShadowPiece",
         "net.minecraft.client.renderer.Lightmap.getBrightness",
         "net.minecraft.world.level.LevelReader.getMaxLocalRawBrightness",
         "net.minecraft.world.level.BlockAndLightGetter.getBrightness",
         "net.minecraft.world.level.BlockAndLightGetter.getRawBrightness",
         "net.minecraft.world.level.lighting.LevelLightEngine.getRawBrightness",
         "net.minecraft.world.level.lighting.LightEngine.getLightValue"
   }
)
@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin<T extends Entity, S extends EntityRenderState> {
   @WrapMethod(method = "getPackedLightCoords")
   private int uranium$lightOncePerPlace(T entity, float partialTicks, Operation<Integer> original) {
      if (!KeptLight.isUsable(entity.level())) {
         return original.call(entity, partialTicks);
      }

      long place = BlockPos.containing(entity.getLightProbePosition(partialTicks)).asLong();
      KeptLight.Holder holder = (KeptLight.Holder)entity;
      if (holder.uranium$hasLight(this, KeptLight.moment(), place)) {
         return holder.uranium$light();
      }

      int light = original.call(entity, partialTicks);
      // The renderer of another mod may have light that changes from frame to frame.
      if (this.getClass().getPackageName().startsWith("net.minecraft.")) {
         holder.uranium$keepLight(this, KeptLight.moment(), place, light);
      }

      return light;
   }

   @WrapMethod(method = "extractShadowPiece")
   private void uranium$groundOncePerPlace(
      S state, Level level, float power, BlockPos.MutableBlockPos pos, ChunkAccess chunk, Operation<Void> original
   ) {
      if (KeptLight.isUsable(level)) {
         KeptLight.addShadow(state, level, power, pos, chunk);
      } else {
         original.call(state, level, power, pos, chunk);
      }
   }
}
