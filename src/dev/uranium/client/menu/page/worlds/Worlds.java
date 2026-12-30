package dev.uranium.client.menu.page.worlds;

import dev.uranium.Uranium;
import dev.uranium.client.menu.data.LastFrame;
import dev.uranium.client.menu.data.WorldFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.NoticeWithLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList.Builder;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList.WorldListEntry;
import net.minecraft.nbt.NbtException;
import net.minecraft.nbt.ReportedNbtException;
import net.minecraft.util.DirectoryLock;
import net.minecraft.world.level.storage.LevelStorageException;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess;
import net.minecraft.world.level.storage.LevelSummary.SymlinkLevelSummary;
import net.minecraft.world.level.validation.ContentValidationException;
import org.jspecify.annotations.Nullable;

final class Worlds {
   private Worlds() {
   }

   private static LevelStorageSource source() {
      return Minecraft.getInstance().getLevelSource();
   }

   static CompletableFuture<List<LevelSummary>> read() throws LevelStorageException {
      return source().loadLevelSummaries(source().findLevelCandidates());
   }

   static WorldFiles.Place placeOf(LevelSummary world) {
      return new WorldFiles.Place(world.getLevelId(), source().getLevelPath(world.getLevelId()), world.getIcon());
   }

   static boolean isInUse(String id) {
      try {
         return DirectoryLock.isLocked(source().getLevelPath(id));
      } catch (IOException e) {
         return false;
      }
   }

   static void play(LevelSummary world, Screen back) {
      Minecraft game = Minecraft.getInstance();
      if (world instanceof SymlinkLevelSummary) {
         warnAboutLinks(back);
      } else {
         game.createWorldOpenFlows().openWorld(world.getLevelId(), () -> game.gui.setScreen(back));
      }
   }

   private static void warnAboutLinks(Screen back) {
      Minecraft game = Minecraft.getInstance();
      game.gui.setScreen(NoticeWithLinkScreen.createWorldSymlinkWarningScreen(() -> game.gui.setScreen(back)));
   }

   static void delete(String id) {
      try (LevelStorageAccess world = source().createAccess(id)) {
         world.deleteLevel();
      } catch (IOException e) {
         SystemToast.onWorldDeleteFailure(Minecraft.getInstance(), id);
         Uranium.LOGGER.error("Could not delete the world {}", id, e);
      }
   }

   static @Nullable EditWorldScreen edit(String id, Screen back) {
      Minecraft game = Minecraft.getInstance();

      LevelStorageAccess world;
      try {
         world = source().validateAndCreateAccess(id);
      } catch (IOException e) {
         SystemToast.onWorldAccessFailure(game, id);
         Uranium.LOGGER.error("Could not open the world {}", id, e);
         return null;
      } catch (ContentValidationException e) {
         Uranium.LOGGER.warn("{}", e.getMessage());
         warnAboutLinks(back);
         return null;
      }

      try {
         return EditWorldScreen.create(game, world, changed -> {
            world.safeClose();
            game.gui.setScreen(back);
         });
      } catch (IOException | NbtException | ReportedNbtException e) {
         world.safeClose();
         SystemToast.onWorldAccessFailure(game, id);
         Uranium.LOGGER.error("Could not read the world {}", id, e);
         return null;
      }
   }

   static void recreate(LevelSummary world, Screen back) {
      WorldSelectionList list = new Builder(Minecraft.getInstance(), back).uploadWorld().build();
      Objects.requireNonNull(list);

      try (WorldListEntry entry = list.new WorldListEntry(list, world)) {
         entry.recreateWorld();
      }
   }

   static boolean resetIcon(LevelStorageAccess world) {
      boolean[] found = new boolean[]{false};
      world.getIconFile().ifPresent(icon -> found[0] = remove(icon));
      found[0] |= remove(LastFrame.fileIn(source().getLevelPath(world.getLevelId())));
      return found[0];
   }

   private static boolean remove(Path picture) {
      try {
         return Files.deleteIfExists(picture);
      } catch (IOException e) {
         Uranium.LOGGER.warn("Could not remove {}: {}", picture, e.toString());
         return false;
      }
   }
}
