package dev.uranium.client.mixin.core;

import com.mojang.renderpearl.backend.vulkan.VulkanFeatureSets;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import dev.uranium.client.terrain.SeenBoxes;
import dev.uranium.client.vulkan.VulkanFeatures;
import java.util.Set;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VulkanFeatureSets.class)
abstract class VulkanFeatureSetsMixin {
   @Inject(method = "optionalFeatureSets", at = @At("RETURN"))
   private static void uranium$addOptionalFeatures(CallbackInfoReturnable<Set<FeatureSet>> cir) {
      if ("false".equals(System.getProperty("uranium.enabled"))) {
         return;
      }

      Set<FeatureSet> sets = (Set<FeatureSet>)cir.getReturnValue();
      sets.add(VulkanFeatures.DRAW_INDIRECT_COUNT_FEATURESET);
      if (SeenBoxes.ON) {
         sets.add(VulkanFeatures.FRAGMENT_STORES_FEATURESET);
      }

      sets.add(VulkanFeatures.LARGE_INDEX_FEATURESET);
      if (!Boolean.getBoolean("uranium.vulkan.checkpoints")) {
         sets.remove(VulkanFeatureSets.AMD_BUFFER_MARKER_FEATURESET);
         sets.remove(VulkanFeatureSets.NV_DIAGNOSTIC_CHECKPOINT_FEATURESET);
      }
   }
}
