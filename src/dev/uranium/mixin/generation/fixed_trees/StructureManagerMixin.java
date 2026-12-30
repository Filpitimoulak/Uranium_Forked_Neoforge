package dev.uranium.mixin.generation.fixed_trees;

import dev.uranium.generation.trees.FixedTrees;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.StructureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Two mineshafts that reach into the same chunk draw from one row of random numbers, one after the other. The game takes them as they lie in its hash set, and
 * after loading that can be another order.
 */
@Mixin(StructureManager.class)
abstract class StructureManagerMixin {
   @ModifyVariable(method = "fillStartsForStructure", at = @At("HEAD"), argsOnly = true)
   private LongSet uranium$inOrder(LongSet starts) {
      return FixedTrees.isActive() && starts.size() > 1 ? FixedTrees.inOrder(starts) : starts;
   }
}
