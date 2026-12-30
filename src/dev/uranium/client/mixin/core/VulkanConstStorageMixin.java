package dev.uranium.client.mixin.core;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VulkanConst.class)
abstract class VulkanConstStorageMixin {
   @ModifyReturnValue(method = "bufferUsageToVk", at = @At("RETURN"))
   private static int uranium$allowStorageRead(int vkUsage, int usage) {
      // vertices may also be copied from, entities.card_corners looks at what the card has written there
      int more = (usage & 32) != 0 ? 1 : 0;
      return (usage & 544) != 0 ? vkUsage | 32 | more : vkUsage;
   }
}
