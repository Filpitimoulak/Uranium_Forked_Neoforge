package dev.uranium.client.mesh;

import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.WeightedVariants;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

final class StateFlags {
   static final int AIR = 1;
   static final int SOLID = 2;
   static final int EMPTY_WHEN_BURIED = 4;

   private StateFlags() {
   }

   static int of(BlockState state, BlockStateModelSet models) {
      if (state.isAir()) {
         return 1;
      }

      if (!state.isSolidRender()) {
         return 0;
      }

      boolean emptyWhenBuried = !state.hasBlockEntity()
         && state.getFluidState().isEmpty()
         && (state.getRenderShape() != RenderShape.MODEL || hasOnlyHiddenFaces(models.get(state)));
      return emptyWhenBuried ? 6 : 2;
   }

   private static boolean hasOnlyHiddenFaces(BlockStateModel model) {
      if (model.getClass() != SingleVariant.class) {
         if (model.getClass() == WeightedVariants.class) {
            for (Weighted<BlockStateModel> variant : ((WeightedVariants)model).list.unwrap()) {
               if (!hasOnlyHiddenFaces(variant.value())) {
                  return false;
               }
            }

            return true;
         } else {
            return false;
         }
      } else {
         return ((SingleVariant)model).model instanceof SimpleModelWrapper part
            && part.quads().getClass() == QuadCollection.class
            && part.getQuads(null).isEmpty();
      }
   }
}
