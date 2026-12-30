package dev.uranium.client.mixin.entities.render_prep;

import dev.uranium.compat.PassesOn;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.uranium.compat.Additions;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(VillagerProfessionLayer.class)
abstract class VillagerProfessionLayerMixin {
   /** Another mod changed this class and may answer differently from villager to villager, so nothing is kept. */
   @Unique
   private static final boolean uranium$changedByOthers = Additions.byOthers(VillagerProfessionLayer.class);
   @Unique
   private final Map<String, Map<Identifier, Identifier>> uranium$idCache = new Object2ObjectOpenHashMap();
   @Unique
   private final Map<String, Map<Holder<?>, Identifier>> uranium$holderCache = new Object2ObjectOpenHashMap();

   @PassesOn("Keeps nothing if another mod changes this class.")
   @WrapMethod(method = "getIdentifier(Ljava/lang/String;Lnet/minecraft/resources/Identifier;)Lnet/minecraft/resources/Identifier;")
   private Identifier uranium$cacheIdentifier(String type, Identifier key, Operation<Identifier> original) {
      if (uranium$changedByOthers) {
         return original.call(type, key);
      }

      Map<Identifier, Identifier> byKey = this.uranium$idCache.computeIfAbsent(type, k -> new Object2ObjectOpenHashMap());
      Identifier cached = byKey.get(key);
      if (cached == null) {
         cached = (Identifier)original.call(new Object[]{type, key});
         byKey.put(key, cached);
      }

      return cached;
   }

   @PassesOn("Keeps nothing if another mod changes this class.")
   @WrapMethod(method = "getIdentifier(Ljava/lang/String;Lnet/minecraft/core/Holder;)Lnet/minecraft/resources/Identifier;")
   private Identifier uranium$cacheHolderIdentifier(String type, Holder<?> holder, Operation<Identifier> original) {
      if (uranium$changedByOthers) {
         return original.call(type, holder);
      }

      Map<Holder<?>, Identifier> byHolder = this.uranium$holderCache.computeIfAbsent(type, k -> new Object2ObjectOpenHashMap());
      Identifier cached = byHolder.get(holder);
      if (cached == null) {
         cached = (Identifier)original.call(new Object[]{type, holder});
         byHolder.put(holder, cached);
      }

      return cached;
   }
}
