package dev.uranium.loader;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforgespi.language.IModInfo;

/** What Uranium asks of the mod loader, here NeoForge. src-fabric holds the same class for Fabric Loader. Works from the mixin plugin on, before mods are built. */
public final class Loader {
   /** The loader's own id, which the lists of other mods leave out. */
   public static final String ID = "neoforge";
   /**
    * Shared mixins this loader leaves out. BlockScanUtilsMixin has a copy of its own in src-neoforge. The other one ends the search for a name before
    * NeoForge has asked the other mods, so they could not name a mob that shows none; entities.asked_names saves that time without it.
    */
   public static final Set<String> REPLACED_MIXINS = Set.of(
      "dev.uranium.mixin.generation.fixed_trees.BlockScanUtilsMixin", "dev.uranium.client.mixin.entities.names.LivingEntityRendererMixin"
   );
   /** Mixin targets that NeoForge gives an overload of its own, the one each loader's game really runs. Constants, so they can stand in a mixin. */
   public static final String SECTION_COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";
   public static final String SECTION_COMPILE_ASYNC = "compileAsync(Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Ljava/util/List;)V";
   public static final String SECTION_COMPILE_SYNC = "compileSync(Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Ljava/util/List;)V";
   public static final String NAME = "NeoForge";
   private static final Map<Path, FileSystem> JARS = new ConcurrentHashMap<>();

   private Loader() {
   }

   public record Mod(String id, String name, String version, List<Path> roots) {
   }

   public static boolean isLoaded(String id) {
      return LoadingModList.get().getModFileById(id) != null;
   }

   public static Optional<Mod> mod(String id) {
      return LoadingModList.get().getMods().stream().filter(mod -> mod.getModId().equals(id)).findFirst().map(Loader::mod);
   }

   /** Every mod, without those that only come inside another one. */
   public static List<Mod> mods() {
      return LoadingModList.get().getMods().stream().map(Loader::mod).toList();
   }

   /** Every mod, also those inside another one. */
   public static List<Mod> allMods() {
      return mods();
   }

   public static Path configDir() {
      return FMLPaths.CONFIGDIR.get();
   }

   public static boolean isClient() {
      return FMLEnvironment.getDist().isClient();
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
