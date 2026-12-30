package dev.uranium.compat;

import dev.uranium.Uranium;
import dev.uranium.module.Surroundings;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.jspecify.annotations.Nullable;

public final class OtherMods implements Surroundings {
   private static final Set<String> NOT_MODS = Set.of("minecraft", "java", "fabricloader");
   private final FabricLoader loader;
   private final Conflicts conflicts;
   private @Nullable Map<String, String> overlapping;

   public OtherMods(FabricLoader loader) {
      this.loader = loader;
      this.conflicts = new Conflicts(
         loader.getConfigDir().resolve("uranium-conflicts.properties"),
         Conflicts.fingerprint(loader.getAllMods().stream().map(mod -> id(mod) + " " + mod.getMetadata().getVersion().getFriendlyString()).toList())
      );
   }

   private static String id(ModContainer mod) {
      return mod.getMetadata().getId();
   }

   public Conflicts conflicts() {
      return this.conflicts;
   }

   @Override
   public boolean isInstalled(String mod) {
      return this.loader.isModLoaded(mod);
   }

   @Override
   public boolean hasFailed(String module) {
      return this.conflicts.hasFailed(module);
   }

   @Override
   public void tryAgain(String module) throws IOException {
      this.conflicts.forget(module);
   }

   @Override
   public @Nullable String overlappingMod(String module) {
      if (this.overlapping == null) {
         this.overlapping = this.findOverlaps();
      }

      return this.overlapping.get(module);
   }

   private Map<String, String> findOverlaps() {
      long start = System.nanoTime();
      Map<String, String> found = new LinkedHashMap<>();
      List<ModContainer> others = this.loader.getAllMods().stream().filter(modx -> !NOT_MODS.contains(id(modx)) && !id(modx).equals("uranium")).toList();

      try {
         Overlaps overlaps = new Overlaps(
            ((ModContainer)this.loader.getModContainer("uranium").orElseThrow()).getRootPaths(), this.loader.getEnvironmentType() == EnvType.CLIENT
         );

         for (ModContainer mod : others) {
            try {
               overlaps.with(id(mod), mod.getRootPaths()).forEach((module, places) -> {
                  found.putIfAbsent(module, id(mod));
                  Uranium.LOGGER.debug("{} and {} both change {}", new Object[]{module, id(mod), places});
               });
            } catch (IOException | RuntimeException e) {
               Uranium.LOGGER.warn("Could not look through {} for changes to the same parts of the game", id(mod), e);
            }
         }
      } catch (IOException e) {
         Uranium.LOGGER.warn("Could not look for other mods that change the same parts of the game", e);
      }

      Uranium.LOGGER.debug("Looked through {} mods in {} ms", others.size(), (System.nanoTime() - start) / 1000000L);
      return found;
   }
}
