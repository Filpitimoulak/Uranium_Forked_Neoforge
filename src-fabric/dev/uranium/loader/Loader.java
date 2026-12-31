package dev.uranium.loader;

import java.nio.file.Path;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

/** What Uranium asks of the mod loader, here Fabric Loader. src-neoforge holds the same class for NeoForge. */
public final class Loader {
   /** The loader's own id, which the lists of other mods leave out. */
   public static final String ID = "fabricloader";
   /** Shared mixins this loader leaves out, because a copy of its own in src-fabric takes their place. */
   public static final Set<String> REPLACED_MIXINS = Set.of();
   /** Mixin targets that NeoForge gives an overload of its own, the one each loader's game really runs. Constants, so they can stand in a mixin. */
   public static final String SECTION_COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";
   public static final String SECTION_COMPILE_ASYNC = "compileAsync(Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;)V";
   public static final String SECTION_COMPILE_SYNC = "compileSync(Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;)V";
   public static final String NAME = "Fabric Loader";

   private Loader() {
   }

   public record Mod(String id, String name, String version, List<Path> roots) {
   }

   public static boolean isLoaded(String id) {
      return FabricLoader.getInstance().isModLoaded(id);
   }

   public static Optional<Mod> mod(String id) {
      return FabricLoader.getInstance().getModContainer(id).map(Loader::mod);
   }

   /** Every mod, without those that only come inside another one. */
   public static List<Mod> mods() {
      return FabricLoader.getInstance().getAllMods().stream().filter(mod -> mod.getContainingMod().isEmpty()).map(Loader::mod).toList();
   }

   /** Every mod, also those inside another one. */
   public static List<Mod> allMods() {
      return FabricLoader.getInstance().getAllMods().stream().map(Loader::mod).toList();
   }

   /** The mob a part of a mob with many parts belongs to, one of those from Level.dragonParts(). */
   public static Entity partParent(Entity part) {
      return ((EnderDragonPart) part).parentMob;
   }

   public static Path configDir() {
      return FabricLoader.getInstance().getConfigDir();
   }

   public static boolean isClient() {
      return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
   }

   private static Mod mod(ModContainer mod) {
      return new Mod(mod.getMetadata().getId(), mod.getMetadata().getName(), mod.getMetadata().getVersion().getFriendlyString(), mod.getRootPaths());
   }
}
