package dev.uranium.compat;

import dev.uranium.Uranium;
import dev.uranium.module.Surroundings;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import org.jspecify.annotations.Nullable;

public final class OtherMods implements Surroundings {
   private static final Set<String> NOT_MODS = Set.of("minecraft", "neoforge");
   private final Conflicts conflicts;
   private @Nullable Map<String, String> overlapping;

   public OtherMods() {
      this.conflicts = new Conflicts(
         FMLPaths.CONFIGDIR.get().resolve("uranium-conflicts.properties"),
         Conflicts.fingerprint(Mods.all().stream().map(mod -> mod.id() + " " + mod.version()).toList())
      );
   }

   public Conflicts conflicts() {
      return this.conflicts;
   }

   @Override
   public boolean isInstalled(String mod) {
      return Mods.isLoaded(mod);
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
      List<Mods.Mod> others = Mods.all().stream().filter(modx -> !NOT_MODS.contains(modx.id()) && !modx.id().equals("uranium")).toList();

      try {
         Overlaps overlaps = new Overlaps(
            Mods.find("uranium").orElseThrow().roots(), FMLEnvironment.getDist().isClient()
         );

         for (Mods.Mod mod : others) {
            try {
               overlaps.with(mod.id(), mod.roots()).forEach((module, places) -> {
                  found.putIfAbsent(module, mod.id());
                  Uranium.LOGGER.debug("{} and {} both change {}", new Object[]{module, mod.id(), places});
               });
            } catch (IOException | RuntimeException e) {
               Uranium.LOGGER.warn("Could not look through {} for changes to the same parts of the game", mod.id(), e);
            }
         }
      } catch (IOException e) {
         Uranium.LOGGER.warn("Could not look for other mods that change the same parts of the game", e);
      }

      Uranium.LOGGER.debug("Looked through {} mods in {} ms", others.size(), (System.nanoTime() - start) / 1000000L);
      return found;
   }
}
