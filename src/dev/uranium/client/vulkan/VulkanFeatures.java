package dev.uranium.client.vulkan;

import com.mojang.renderpearl.backend.vulkan.VulkanFeatureSets;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import com.mojang.renderpearl.backend.vulkan.init.VulkanFeature;
import java.util.Set;

public final class VulkanFeatures {
   public static final FeatureSet DRAW_INDIRECT_COUNT_FEATURESET = new FeatureSet(
      "Uranium Draw Indirect Count", Set.of(), Set.of(new VulkanFeature(VulkanFeatureSets.VK12_FEATURES_STRUCT, "drawIndirectCount"))
   );

   /** A shader for pixels may write into buffers, for terrain.seen_boxes. */
   public static final FeatureSet FRAGMENT_STORES_FEATURESET = new FeatureSet(
      "Uranium Fragment Stores", Set.of(), Set.of(new VulkanFeature(VulkanFeatureSets.VK10_FEATURES_STRUCT, "fragmentStoresAndAtomics"))
   );

   // Without it an index buffer may only name the first 16,777,215 corners.
   public static final FeatureSet LARGE_INDEX_FEATURESET = new FeatureSet(
      "Uranium Large Indices", Set.of(), Set.of(new VulkanFeature(VulkanFeatureSets.VK10_FEATURES_STRUCT, "fullDrawIndexUint32"))
   );

   private VulkanFeatures() {
   }
}
