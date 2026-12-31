package dev.uranium.compat;

import dev.uranium.loader.Loader;

import dev.uranium.Uranium;
import dev.uranium.module.Surroundings;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public final class OtherMods implements Surroundings {
   private static final Set<String> NOT_MODS = Set.of("minecraft", "java", Loader.ID);
   private final Conflicts conflicts;
   private @Nullable Map<String, String> overlapping;

   public OtherMods() {
      this.conflicts = new Conflicts(
         Loader.configDir().resolve("uranium-conflicts.properties"),
         Conflicts.fingerprint(Loader.allMods().stream().map(mod -> mod.id() + " " + mod.version()).toList())
      );
   }

   private static String id(Loader.Mod mod) {
      return mod.id();
   }

   public Conflicts conflicts() {
      return this.conflicts;
   }

   @Override
   public boolean isInstalled(String mod) {
      return Loader.isLoaded(mod);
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
      List<Loader.Mod> others = Loader.allMods().stream().filter(modx -> !NOT_MODS.contains(id(modx)) && !id(modx).equals("uranium")).toList();

      try {
         Overlaps overlaps = new Overlaps(
            Loader.mod("uranium").orElseThrow().roots(), Loader.isClient()
         );

         for (Loader.Mod mod : others) {
            try {
               overlaps.with(id(mod), mod.roots()).forEach((module, places) -> {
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
