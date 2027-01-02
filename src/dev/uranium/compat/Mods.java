package dev.uranium.compat;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforgespi.language.IModInfo;

/** The mods NeoForge has found. Reads its loading mod list, so it works from the mixin plugin on, before the mods are built. */
public final class Mods {
   private static final Map<Path, FileSystem> JARS = new ConcurrentHashMap<>();

   private Mods() {
   }

   public record Mod(String id, String name, String version, List<Path> roots) {
   }

   public static boolean isLoaded(String id) {
      return modList().getModFileById(id) != null;
   }

   public static Optional<Mod> find(String id) {
      return modList().getMods().stream().filter(mod -> mod.getModId().equals(id)).findFirst().map(Mods::mod);
   }

   public static List<Mod> all() {
      return modList().getMods().stream().map(Mods::mod).toList();
   }

   /** The jars and folders the mods were found in, each once and in the order of their paths. Not what lies inside the jar of another mod. */
   public static List<Path> files() {
      return modList().getMods().stream()
         .flatMap(mod -> mod.getOwningFile().getFile().getContents().getContentRoots().stream())
         .filter(root -> root.getFileSystem() == FileSystems.getDefault())
         .distinct()
         .sorted()
         .toList();
   }

   private static LoadingModList modList() {
      return FMLLoader.getCurrent().getLoadingModList();
   }

   private static Mod mod(IModInfo info) {
      return new Mod(info.getModId(), info.getDisplayName(), info.getVersion().toString(), roots(info));
   }

   /** The folders a mod's files lie in, a jar opened as one. */
   private static List<Path> roots(IModInfo info) {
      List<Path> roots = new ArrayList<>();
      for (Path root : info.getOwningFile().getFile().getContents().getContentRoots()) {
         if (Files.isDirectory(root)) {
            roots.add(root);
         } else {
            FileSystem jar = JARS.computeIfAbsent(root, path -> {
               try {
                  return FileSystems.newFileSystem(path);
               } catch (IOException e) {
                  return null;
               }
            });
            if (jar != null) {
               roots.add(jar.getPath("/"));
            }
         }
      }
      return roots;
   }
}
