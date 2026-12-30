package dev.uranium.client.menu.page.pause;

import dev.uranium.client.menu.data.LanPort;
import dev.uranium.client.menu.layout.Arrangement;
import dev.uranium.client.menu.layout.Rows;
import dev.uranium.client.menu.page.Make;
import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.MenuItem;
import dev.uranium.client.menu.widget.Sound;
import dev.uranium.client.menu.widget.TextField;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.MinecraftServer.MultiplayerScope;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.HttpUtil;
import net.minecraft.world.level.GameType;

final class LanPage extends Page {
   private final PausePage pause;
   private final IntegratedServer server = this.minecraft.getSingleplayerServer();
   private final boolean worldAllowsCommands = this.server.getWorldData().isAllowCommands();
   private final GameType worldMode = this.server.getWorldData().getGameType();
   private GameType mode = this.worldMode;
   private boolean commands = this.worldAllowsCommands && this.server.getGuestCommandAccess();
   private String port = "";

   LanPage(Screen parent, PausePage pause) {
      super("uranium.lan", "menu.multiplayerOptions.button", parent);
      this.pause = pause;
   }

   @Override
   protected Screen vanilla() {
      return new WorldOptionsScreen(this.parent, this.minecraft.level);
   }

   @Override
   protected Arrangement content() {
      return new Rows(
         List.of(
            Make.cycle(
                  "uranium.lan.mode",
                  "options.worldOptions.game_mode",
                  () -> List.of(GameType.values()),
                  this::modeNow,
                  mode -> this.mode = mode,
                  mode -> mode.getShortDisplayName().getString()
               )
               .lockedBecause(this::whyNoOtherMode),
            Make.toggle("uranium.lan.commands", "options.worldOptions.guest.command_access", () -> this.commands, on -> this.commands = on)
               .lockedBecause(this::whyNoCommands)
               .withTip(this::aboutCommands),
            new TextField(
               "uranium.lan.port",
               Words.of("uranium.lan.port", "lanServer.port"),
               this.port,
               5,
               Words.areOurs() ? Words.ours("uranium.lan.port.random") : "",
               LanPort::isDigit,
               port -> this.port = port
            )
         )
      );
   }

   @Override
   protected List<MenuItem> footer() {
      return List.of(
         new MenuItem("start", Words.of("uranium.lan.start", "lanServer.start"), this::start),
         new MenuItem("cancel", CommonComponents.GUI_CANCEL.getString(), () -> this.goBack())
      );
   }

   private String whyNoOtherMode() {
      if (this.server.isHardcore()) {
         return I18n.get("options.worldOptions.game_mode.disabled.tooltip");
      } else {
         return !this.worldAllowsCommands && !this.commands
            ? Words.of("uranium.lan.mode.locked", "options.worldOptions.game_mode.disabled.operator.tooltip")
            : "";
      }
   }

   private GameType modeNow() {
      return this.whyNoOtherMode().isEmpty() ? this.mode : this.worldMode;
   }

   private String whyNoCommands() {
      if (this.server.isDemo()) {
         return I18n.get("options.worldOptions.allow_commands.disabled.demo.tooltip");
      } else {
         return !this.worldAllowsCommands && this.server.isHardcore() && !this.minecraft.player.permissions().hasPermission(Permissions.COMMANDS_OWNER)
            ? I18n.get("options.worldOptions.allow_commands.disabled.tooltip")
            : "";
      }
   }

   private String aboutCommands() {
      String about = Words.of("uranium.lan.commands.about", "options.worldOptions.guest.command_access.tooltip");
      return this.worldAllowsCommands ? about : Words.of("uranium.lan.commands.world", "options.worldOptions.allow_commands.tooltip");
   }

   private void start() {
      int port = this.port.isEmpty() ? HttpUtil.getAvailablePort() : LanPort.parse(this.port);
      if (port < 0) {
         this.menu.refuse(Words.ours("uranium.lan.port.wrong"));
      } else if (!HttpUtil.isPortAvailable(port)) {
         this.menu.refuse(Words.ours("uranium.lan.port.taken"));
      } else {
         this.applyRules();
         if (!this.server.publishServer(MultiplayerScope.LAN, port)) {
            this.menu.refuse(I18n.get("commands.publish.failed"));
         } else {
            Component message = Component.translatable("menu.multiplayerOptions.publish.started.lan", ComponentUtils.copyOnClickText(String.valueOf(port)));
            this.minecraft.gui.hud.getChat().addClientSystemMessage(message);
            this.minecraft.getNarrator().saySystemQueued(message);
            this.minecraft.updateTitle();
            this.menu.play(Sound.PRESS);
            this.minecraft.gui.setScreen(this.pause);
            this.pause.isOpenAt(port);
         }
      }
   }

   private void applyRules() {
      GameType mode = this.modeNow();
      if (this.commands && !this.worldAllowsCommands) {
         this.server.setWorldAllowCommands(true);
      }

      if (this.commands && !this.server.isHardcore() && this.server.forceGameMode()) {
         this.server.setForceGameMode(false);
      }

      if (mode != this.worldMode) {
         this.server.setWorldGameType(mode);
      }

      if (this.commands != this.server.getGuestCommandAccess()) {
         this.server.setGuestCommandAccess(this.commands);
      }
   }
}
