package dev.uranium.client.report;

import com.mojang.blaze3d.platform.NativeImage;
import dev.uranium.Uranium;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** One report: a folder with a picture, a second one if F3 was open, and a text. It stays on this computer. */
final class Report {
   private static final String FOLDER = "uranium-reports";
   private final Minecraft game;
   private final boolean debugScreen;
   private final String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss"));
   private final CompletableFuture<Path> folder;
   private final List<CompletableFuture<?>> files = new ArrayList<>();
   private boolean debugTaken;

   Report(Minecraft game) {
      this.game = game;
      this.debugScreen = game.debugEntries.isOverlayVisible();
      Path all = game.gameDirectory.toPath().resolve(FOLDER);
      this.folder = CompletableFuture.supplyAsync(() -> make(all, this.time), Util.ioPool());
   }

   private static Path make(Path all, String time) {
      try {
         Files.createDirectories(all);
         Path folder = all.resolve(time);

         for (int i = 2; Files.exists(folder); i++) {
            folder = all.resolve(time + "-" + i);
         }

         return Files.createDirectory(folder);
      } catch (IOException e) {
         throw new java.io.UncheckedIOException(e);
      }
   }

   /** The frame is drawn. True: it was the last one that is needed. */
   boolean takeFrame() {
      if (this.debugScreen && !this.debugTaken) {
         this.debugTaken = true;
         this.picture("screenshot-with-F3.png");
         this.game.debugEntries.setOverlayVisible(false);
         return false;
      }

      try {
         this.picture("screenshot.png");
         this.files.add(this.write(ReportText.of(this.game)));
      } catch (RuntimeException e) {
         this.files.add(CompletableFuture.failedFuture(e));
      }

      this.putBack();
      CompletableFuture.allOf(this.files.toArray(new CompletableFuture[0]))
         .orTimeout(30L, TimeUnit.SECONDS)
         .thenCombine(this.folder, (nothing, folder) -> folder)
         .whenComplete((folder, error) -> this.game.execute(() -> this.tell(folder, error)));
      return true;
   }

   void giveUp() {
      this.putBack();
   }

   private void putBack() {
      if (this.debugTaken) {
         this.game.debugEntries.setOverlayVisible(true);
      }
   }

   private void picture(String name) {
      CompletableFuture<NativeImage> image = new CompletableFuture<>();
      this.files.add(this.folder.thenAcceptBothAsync(image, (folder, pixels) -> {
         try (pixels) {
            pixels.writeToFile(folder.resolve(name));
         } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
         }
      }, Util.ioPool()));
      Screenshot.takeScreenshot(this.game.gameRenderer.mainRenderTarget(), image::complete);
   }

   private CompletableFuture<Void> write(CompletableFuture<String> text) {
      return this.folder.thenAcceptBothAsync(text, (folder, written) -> {
         try {
            Files.writeString(folder.resolve("report.txt"), written, StandardCharsets.UTF_8);
         } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
         }
      }, Util.ioPool());
   }

   private void tell(Path folder, Throwable error) {
      if (error != null) {
         Uranium.LOGGER.warn("Could not write the whole report", error);
         this.game.showDebugChat(Component.translatable("uranium.report.failed"));
      } else {
         Component link = Component.literal(FOLDER + "/" + folder.getFileName())
            .withStyle(style -> style.applyFormat(ChatFormatting.UNDERLINE).withClickEvent(new ClickEvent.OpenFile(folder.toAbsolutePath())));
         this.game.showDebugChat(Component.translatable("uranium.report.saved", link));
      }
   }
}
