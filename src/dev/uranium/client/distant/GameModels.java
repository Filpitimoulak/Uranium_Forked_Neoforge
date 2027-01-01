package dev.uranium.client.distant;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.WeightedVariants;
import net.minecraft.client.renderer.block.dispatch.multipart.MultiPartModel;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.util.random.Weighted;

/** Which block models are the game's own. */
final class GameModels {
   private GameModels() {
   }

   /** Whether it is one of the game's own, all the way in, with tints the game knows, so that its parts say everything about it. */
   static boolean isGameOwn(BlockStateModel model) {
      if (model.getClass() == SingleVariant.class) {
         return ((SingleVariant)model).model instanceof SimpleModelWrapper part && part.quads().getClass() == QuadCollection.class && hasKnownTints(part.quads());
      } else if (model.getClass() == WeightedVariants.class) {
         for (Weighted<BlockStateModel> variant : ((WeightedVariants)model).list.unwrap()) {
            if (!isGameOwn(variant.value())) {
               return false;
            }
         }

         return true;
      } else if (model.getClass() == MultiPartModel.class) {
         for (MultiPartModel.Selector<BlockStateModel> selector : ((MultiPartModel)model).shared.selectors) {
            if (!isGameOwn(selector.model())) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   private static boolean hasKnownTints(QuadCollection quads) {
      for (BakedQuad quad : quads.getAll()) {
         int tint = quad.materialInfo().tintIndex();
         if (tint < -1 || tint > 15) {
            return false;
         }
      }

      return true;
   }
}
