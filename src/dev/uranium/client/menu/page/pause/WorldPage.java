package dev.uranium.client.menu.page.pause;

import dev.uranium.client.menu.layout.Arrangement;
import dev.uranium.client.menu.layout.Rows;
import dev.uranium.client.menu.page.Make;
import dev.uranium.client.menu.page.Online;
import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.Cycle;
import dev.uranium.client.menu.widget.Link;
import dev.uranium.client.menu.widget.Widget;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.options.HasDifficultyReaction;
import net.minecraft.client.gui.screens.options.HasGamemasterPermissionReaction;
import net.minecraft.client.gui.screens.options.InWorldGameRulesScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundChangeDifficultyPacket;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.Difficulty;
import org.jspecify.annotations.Nullable;

final class WorldPage extends Page implements HasDifficultyReaction, HasGamemasterPermissionReaction {
   private final PausePage pause;
   private @Nullable Difficulty wanted;

   WorldPage(PausePage pause) {
      super("uranium.pause.world", "options.worldOptions.title", pause);
      this.pause = pause;
   }

   @Override
   public Component getTitle() {
      return this.minecraft.isLocalServer() ? super.getTitle() : Component.literal(Words.of("uranium.pause.server", "options.worldOptions.title"));
   }

   @Override
   protected Screen vanilla() {
      return new WorldOptionsScreen(this.parent, this.minecraft.level);
   }

   @Override
   protected Arrangement content() {
      return new Rows(
         List.of(
            this.difficulty(),
            this.lan(),
            new Link(
               "uranium.advancements",
               Words.of("uranium.advancements", "gui.advancements"),
               () -> this.open(new AdvancementsScreen(this.minecraft.player.connection.getAdvancements(), this))
            ),
            new Link(
               "uranium.statistics", Words.of("uranium.statistics", "gui.stats"), () -> this.open(new StatsScreen(this, this.minecraft.player.getStats()))
            ),
            this.gameRules(),
            new Link(
               "uranium.more.world",
               Words.of("uranium.more.world", "options.worldOptions.button"),
               () -> this.open(new WorldOptionsScreen(this, this.minecraft.level))
            ),
            this.otherPlayers(),
            this.friends()
         )
      );
   }

   private Cycle difficulty() {
      return (Cycle)new Cycle("uranium.options.difficulty", Words.of("uranium.options.difficulty", "options.difficulty"), new Cycle.Setting() {
         @Override
         public String text() {
            return WorldPage.this.difficultyNow().getDisplayName().getString();
         }

         @Override
         public boolean isOff() {
            return false;
         }

         @Override
         public void step(int direction) {
            WorldPage.this.wanted = Make.next(List.of(Difficulty.values()), WorldPage.this.difficultyNow(), direction);
         }
      }).lockedBecause(this::whyNoDifficulty);
   }

   private String whyNoDifficulty() {
      if (this.minecraft.level == null || this.minecraft.player == null) {
         return "";
      }

      if (this.minecraft.level.getLevelData().isHardcore()) {
         return I18n.get("options.worldOptions.difficulty.disabled.hardcore.tooltip");
      }

      if (this.minecraft.level.getLevelData().isDifficultyLocked()) {
         return I18n.get("options.worldOptions.difficulty.disabled.locked.tooltip");
      }

      IntegratedServer server = this.minecraft.getSingleplayerServer();
      boolean allowed = this.minecraft.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
         || server != null && server.isSingleplayerOwner(this.minecraft.player.nameAndId());
      return allowed ? "" : I18n.get("options.worldOptions.difficulty.disabled.operator.tooltip");
   }

   private Difficulty difficultyNow() {
      return this.wanted != null ? this.wanted : (this.minecraft.level == null ? Difficulty.NORMAL : this.minecraft.level.getDifficulty());
   }

   @Override
   public void onDifficultyChanged() {
      if (this.wanted == null
         || this.minecraft.level != null && this.minecraft.level.getDifficulty() == this.wanted
         || !this.whyNoDifficulty().isEmpty()) {
         this.wanted = null;
         this.menu.refresh();
      }
   }

   @Override
   public void onGamemasterPermissionChanged(boolean allowed) {
      this.wanted = null;
      this.rebuild();
   }

   @Override
   public void removed() {
      super.removed();
      if (this.wanted != null
         && this.minecraft.level != null
         && this.minecraft.player != null
         && this.minecraft.level.getDifficulty() != this.wanted
         && this.whyNoDifficulty().isEmpty()) {
         this.minecraft.player.connection.send(new ServerboundChangeDifficultyPacket(this.wanted));
      }

      this.wanted = null;
   }

   private Widget lan() {
      IntegratedServer server = this.minecraft.getSingleplayerServer();
      if (server == null) {
         String why = Words.ours("uranium.world_menu.sp_only");
         return new Link("uranium.pause.lan", Words.of("uranium.pause.lan", "menu.multiplayerOptions.button"), () -> this.menu.refuse(why)).withTip(why);
      } else {
         return server.isPublished()
            ? new Link(
               "uranium.pause.lan",
               Words.of("uranium.world_menu.manage_lan", "options.worldOptions.button"),
               () -> Words.ours("uranium.world_menu.lan_port", server.getPort()),
               () -> this.open(new WorldOptionsScreen(this, this.minecraft.level))
            )
            : new Link("uranium.pause.lan", Words.of("uranium.pause.lan", "menu.multiplayerOptions.button"), () -> this.open(new LanPage(this, this.pause)));
      }
   }

   private Widget gameRules() {
      return new Link("uranium.world_menu.game_rules", Words.of("uranium.world_menu.game_rules", "editGamerule.inGame.button"), () -> {
         String why = this.whyNoGameRules();
         if (!why.isEmpty()) {
            this.menu.refuse(why);
         } else {
            if (this.minecraft.player != null) {
               this.open(new InWorldGameRulesScreen(this.minecraft.player.connection, result -> this.minecraft.gui.setScreen(this), this));
            }
         }
      }).withTip(this::whyNoGameRules);
   }

   private String whyNoGameRules() {
      IntegratedServer server = this.minecraft.getSingleplayerServer();
      if (server != null && server.isHardcore()) {
         return I18n.get("editGamerule.inGame.disabled.hardcore.tooltip");
      }

      boolean allowed = this.minecraft.player != null && this.minecraft.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
      return allowed ? "" : I18n.get("editGamerule.inGame.disabled.tooltip");
   }

   private Widget otherPlayers() {
      String why = this.minecraft.isMultiplayerServer() ? "" : I18n.get("menu.other_players.no_players");
      return new Link("uranium.pause.reporting", Words.of("uranium.pause.reporting", "menu.other_players"), () -> {
         if (why.isEmpty()) {
            this.open(new SocialInteractionsScreen(this));
         } else {
            this.menu.refuse(why);
         }
      }).withTip(why);
   }

   private Widget friends() {
      String why = this.minecraft.isOfflineDeveloperMode() ? I18n.get("title.multiplayer.disabled") : Online.whyNot();
      return new Link(
            "uranium.more.friends",
            Words.of("uranium.more.friends", "gui.friends.title"),
            () -> {
               if (!why.isEmpty()) {
                  this.menu.refuse(why);
               } else {
                  OnlineOptionsScreen.confirmFriendsListEnabled(
                     this.minecraft, () -> this.minecraft.gui.setScreen(new FriendsOverlayScreen(this.minecraft, this)), this
                  );
               }
            }
         )
         .withTip(why);
   }
}
