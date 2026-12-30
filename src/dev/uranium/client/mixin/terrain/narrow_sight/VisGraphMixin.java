package dev.uranium.client.mixin.terrain.narrow_sight;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.uranium.client.terrain.Openings;
import java.util.BitSet;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(VisGraph.class)
abstract class VisGraphMixin {
   @Shadow
   @Final
   private BitSet bitSet;

   @WrapMethod(method = "resolve")
   private VisibilitySet uranium$findOpenings(Operation<VisibilitySet> original) {
      // First, because the game fills the bits while it searches.
      Openings openings = Openings.of(this.bitSet.toLongArray());
      VisibilitySet result = original.call();
      ((Openings.Holder)result).uranium$setOpenings(openings);
      return result;
   }
}
