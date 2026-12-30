package dev.uranium.client.menu.page.options;

import com.mojang.realmsclient.RealmsMainScreen;
import dev.uranium.client.developer.Developer;
import dev.uranium.client.menu.page.Online;
import dev.uranium.client.menu.page.Swap;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.page.developer.DeveloperPage;
import dev.uranium.client.menu.widget.Link;
import dev.uranium.client.menu.widget.Widget;
import java.util.List;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraft.client.resources.language.I18n;

final class MorePage extends SettingsPage {
   MorePage(Screen parent) {
      super("uranium.more", "createWorld.tab.more.title", parent);
   }

   @Override
   protected Screen vanilla() {
      return new OptionsScreen(this.parent, this.options);
   }

   @Override
   protected void addRows(List<Widget> rows) {
      rows.add(this.link("uranium.more.interface", "uranium.more.interface", () -> new InterfacePage(this)));
      rows.add(this.developer());
      rows.add(this.link("uranium.more.online", "options.online", () -> new OnlineOptionsScreen(this, this.options)));
      rows.add(this.telemetry());
      rows.add(this.link("uranium.more.credits", "options.credits_and_attribution", () -> new CreditsAndAttributionScreen(this)));
      rows.add(this.link("uranium.more.skin_screen", "options.skinCustomisation.title", () -> Swap.original(new SkinCustomizationScreen(this, this.options))));
      if (this.minecraft.level == null) {
         rows.add(this.onlyOnline("uranium.more.realms", "menu.online", () -> this.open(new RealmsMainScreen(this))));
         rows.add(this.link("uranium.more.title_screen", "narrator.screen.title", () -> Swap.original(new TitleScreen())));
         rows.add(this.onlyOnline("uranium.more.friends", "gui.friends.title", this::friends));
      }
   }

   private Widget developer() {
      String why = Developer.isAvailable() ? "" : Words.ours("uranium.disabled_in_optimizations");
      return new Link("uranium.more.developer", Words.of("uranium.more.developer", "uranium.developer"), () -> {
         if (why.isEmpty()) {
            this.open(new DeveloperPage(this));
         } else {
            this.menu.refuse(why);
         }
      }).withTip(why);
   }

   private Widget telemetry() {
      String why = this.minecraft.allowsTelemetry() ? "" : I18n.get("options.telemetry.disabled");
      return new Link("uranium.more.telemetry", Words.of("uranium.more.telemetry", "options.telemetry"), () -> {
         if (why.isEmpty()) {
            this.open(new TelemetryInfoScreen(this, this.options));
         } else {
            this.menu.refuse(why);
         }
      }).withTip(why);
   }

   private Widget onlyOnline(String key, String gameKey, Runnable action) {
      String why = Online.whyNot();
      return new Link(key, Words.of(key, gameKey), () -> {
         if (why.isEmpty()) {
            action.run();
         } else {
            this.menu.refuse(why);
         }
      }).withTip(why);
   }

   private void friends() {
      if (this.minecraft.isOfflineDeveloperMode()) {
         this.menu.refuse(I18n.get("title.multiplayer.disabled"));
      } else {
         OnlineOptionsScreen.confirmFriendsListEnabled(this.minecraft, () -> this.minecraft.gui.setScreen(new FriendsOverlayScreen(this.minecraft, this)), this);
      }
   }
}
