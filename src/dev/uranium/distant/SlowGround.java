package dev.uranium.distant;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import org.jspecify.annotations.Nullable;

/** Worlds whose ground another mod works out in such large pieces that distant land would never be finished. */
public final class SlowGround {
   /** Namespace of the mod's kinds of functions, and its name for the log. Asked is the world, not the list of mods: worlds that don't use the functions keep their distant land. */
   private static final Map<String, String> MODS = Map.of("reterraforged", "ReTerraForged");

   private SlowGround() {
   }

   /** The name of the mod, or null if distant land can work here. */
   public static @Nullable String of(NoiseRouter router) {
      Search search = new Search();
      List.of(
         router.temperature(), router.vegetation(), router.continents(), router.erosion(), router.depth(), router.ridges(), router.chunkSurfaceLevel(), router.finalDensity()
      ).forEach(search::rewrite);
      return search.found;
   }

   /** Goes through all functions and changes none. */
   private static final class Search implements DfRewriteRule {
      private final Set<DensityFunction> seen = Collections.newSetFromMap(new IdentityHashMap<>());
      private @Nullable String found;

      @Override
      public DensityFunction rewrite(DensityFunction function) {
         if (this.found == null && this.seen.add(function)) {
            if (function instanceof DensityFunctions.HolderHolder reference) {
               this.rewrite(reference.function().value());
            } else {
               Identifier type = BuiltInRegistries.DENSITY_FUNCTION_TYPE.getKey(function.codec());
               this.found = type == null ? null : MODS.get(type.getNamespace());
               if (this.found == null) {
                  function.rewriteChildren(this);
               }
            }
         }

         return function;
      }
   }
}
