package dev.uranium.client.mixin.terrain.narrow_sight;

import dev.uranium.client.terrain.Openings;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(CompiledSectionMesh.class)
abstract class CompiledSectionMeshMixin implements Openings.Holder {
   @Shadow
   @Final
   private VisibilitySet visibilitySet;

   @Override
   public @Nullable Openings uranium$openings() {
      return ((Openings.Holder)this.visibilitySet).uranium$openings();
   }
}
