package dev.uranium.mixin.generation.templates;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The game loads a building while it holds a lock of the map. Bringing an old file up to date waits for other threads, and a worker that waits takes on other work: often
 * the next structure, which asks the same map. Then the game stops with "Recursive update", or two workers wait for each other for good.
 */
@Mixin(StructureTemplateManager.class)
abstract class StructureTemplateManagerMixin {
   /** Goes up when the data packs are loaded again. */
   @Unique
   private volatile int uranium$round;

   @WrapOperation(method = "get", at = @At(value = "INVOKE", target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"))
   private Object uranium$loadWithoutLock(Map<Identifier, Optional<StructureTemplate>> map, Object key, Function<Identifier, Optional<StructureTemplate>> load, Operation<Object> original) {
      Identifier id = (Identifier)key;
      Optional<StructureTemplate> known = map.get(id);
      if (known != null) {
         return known;
      }

      // Two threads may load the same one. Both get what the first of them has put there.
      int round = this.uranium$round;
      Optional<StructureTemplate> loaded = load.apply(id);
      Optional<StructureTemplate> first = map.putIfAbsent(id, loaded);
      if (first != null) {
         return first;
      }

      if (round != this.uranium$round) {
         // Comes from the data packs before.
         map.remove(id, loaded);
      }

      return loaded;
   }

   @Inject(method = "onResourceManagerReload", at = @At(value = "INVOKE", target = "Ljava/util/Map;clear()V"))
   private void uranium$forget(CallbackInfo info) {
      this.uranium$round++;
   }
}
