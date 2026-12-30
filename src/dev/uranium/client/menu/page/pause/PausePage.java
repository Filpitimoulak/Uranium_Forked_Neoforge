package dev.uranium.client.menu.page.pause;

import dev.uranium.client.menu.layout.Arrangement;
import dev.uranium.client.menu.layout.Centred;
import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.page.options.VideoPage;
import dev.uranium.client.menu.widget.MenuItem;
import dev.uranium.client.menu.widget.Sound;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.NowPlayingToast;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.chat.report.Report;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.Dialogs;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DialogTags;

public final class PausePage extends Page {
   private static final String BACK = "back";
   private static final int LEAVE_SLOT = 4;

   public PausePage() {
      super("uranium.pause", "menu.paused", null);
   }

   @Override
   protected Screen vanilla() {
      return new PauseScreen(true);
   }

   @Override
   public Component getTitle() {
      return this.minecraft.isMultiplayerServer() ? Component.literal(Words.of("uranium.pause.menu", "menu.game")) : super.getTitle();
   }

   @Override
   protected Arrangement content() {
      List<MenuItem> items = new ArrayList<>();
      items.add(new MenuItem("back", Words.of("uranium.pause.back", "menu.returnToGame"), () -> this.goBack()));
      items.add(new MenuItem("video", Words.of("uranium.video", "options.video"), () -> this.open(new VideoPage(this))));
      items.add(new MenuItem("options", Words.of("uranium.options", "menu.options"), () -> this.open(new OptionsScreen(this, this.minecraft.options))));
      String worldLabel = this.minecraft.isLocalServer()
         ? Words.of("uranium.pause.world", "options.worldOptions.button")
         : Words.of("uranium.pause.server", "options.worldOptions.button");
      items.add(new MenuItem("world", worldLabel, () -> this.open(new WorldPage(this))));
      String leave = this.minecraft.isLocalServer()
         ? Words.of("uranium.pause.leave", "menu.returnToMenu")
         : CommonComponents.disconnectButtonLabel(false).getString();
      MenuItem quit = new MenuItem("leave", leave, this::leave);
      if (this.minecraft.getReportingContext().hasDraftReport()) {
         quit.withTip(I18n.get("menu.disconnect.draft_report.tooltip"));
      }

      items.add(quit);
      return new Centred(items, false, 4);
   }

   @Override
   protected List<MenuItem> footer() {
      List<MenuItem> items = new ArrayList<>();
      this.additions().ifPresent(dialog -> items.add(this.addition((Holder<Dialog>)dialog)));
      return items;
   }

   private Optional<? extends Holder<Dialog>> additions() {
      ClientPacketListener connection = this.minecraft.player.connection;
      Registry<Dialog> dialogs = connection.registryAccess().lookupOrThrow(Registries.DIALOG);
      HolderSet<Dialog> additions = dialogs.get(DialogTags.PAUSE_SCREEN_ADDITIONS).orElse(null);
      if (additions != null && additions.size() > 0) {
         return additions.size() == 1 ? Optional.of(additions.get(0)) : dialogs.get(Dialogs.CUSTOM_OPTIONS);
      } else {
         return connection.serverLinks().isEmpty() ? Optional.empty() : dialogs.get(Dialogs.SERVER_LINKS);
      }
   }

   private MenuItem addition(Holder<Dialog> dialog) {
      MenuItem item = new MenuItem("addition", Words.plain(dialog.value().common().computeExternalTitle().getString()), () -> {
         this.menu.play(Sound.OPEN);
         this.minecraft.player.connection.showDialog(dialog, this);
      });
      item.withTip(I18n.get("menu.custom_options.tooltip").replace('\n', ' '));
      return item;
   }

   private void leave() {
      this.menu.play(Sound.PRESS);
      this.minecraft
         .getReportingContext()
         .draftReportHandled(
            this.minecraft, this, () -> this.minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true, Report::isUnreportableLater
         );
   }

   void isOpenAt(int port) {
      this.menu.focusQuietly("back");
      this.menu.notice(Words.ours("uranium.lan.opened", port));
   }

   @Override
   public void added() {
      boolean fromGame = this.comesFromGame();
      super.added();
      if (fromGame) {
         this.menu.focusQuietly("back");
         if (this.minecraft.isWindowActive()) {
            this.menu.play(Sound.OPEN);
         }
      }
   }

   @Override
   public void onClose() {
      super.onClose();
      this.minecraft.mouseHandler.grabMouse();
   }

   @Override
   protected boolean otherKey(KeyEvent event) {
      return this.friendsKey(event);
   }

   public boolean showsSong() {
      return this.minecraft.options.musicToast().get().renderInPauseScreen() && this.minecraft.options.getFinalSoundSourceVolume(SoundSource.MUSIC) > 0.0F;
   }

   @Override
   public void tick() {
      if (this.showsSong()) {
         NowPlayingToast.tickMusicNotes();
      }
   }

   @Override
   protected void drawOver(GuiGraphicsExtractor graphics) {
      if (this.showsSong()) {
         NowPlayingToast.extractToast(graphics, this.font);
      }
   }
}
