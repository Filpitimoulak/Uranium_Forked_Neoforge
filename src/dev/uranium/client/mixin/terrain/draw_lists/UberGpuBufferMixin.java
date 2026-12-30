package dev.uranium.client.mixin.terrain.draw_lists;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.UberGpuBuffer;
import com.mojang.blaze3d.vertex.TlsfAllocator.Allocation;
import dev.uranium.client.terrain.SectionDrawCache;
import java.util.Map;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(UberGpuBuffer.class)
abstract class UberGpuBufferMixin {
   @Shadow
   @Final
   private Map<Object, Allocation> allocationMap;

   @WrapOperation(
      method = "uploadStagedAllocations",
      at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")
   )
   private Object uranium$onAllocated(Map<Object, Object> map, Object key, Object allocation, Operation<Object> original) {
      Object previous = original.call(new Object[]{map, key, allocation});
      SectionDrawCache.invalidate(key);
      return previous;
   }

   @WrapOperation(
      method = "freeAllocation",
      at = @At(value = "INVOKE", target = "Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;")
   )
   private Object uranium$onFreed(Map<Object, Object> map, Object key, Operation<Object> original) {
      Object freed = original.call(new Object[]{map, key});
      if (freed != null) {
         SectionDrawCache.invalidate(key);
      }

      return freed;
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void uranium$onClosed(CallbackInfo ci) {
      this.allocationMap.keySet().forEach(SectionDrawCache::invalidate);
   }
}
