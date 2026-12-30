package dev.uranium.client.menu.page.developer;

import dev.uranium.client.developer.Act;
import dev.uranium.client.menu.layout.Arrangement;
import dev.uranium.client.menu.layout.Rows;
import dev.uranium.client.menu.page.Make;
import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.PlainPage;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.Link;
import dev.uranium.client.menu.widget.Widget;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;

final class ActsPage extends Page {
   private final boolean shows;

   ActsPage(Screen parent, boolean shows) {
      super(shows ? "uranium.shows" : "uranium.tests", shows ? "uranium.shows" : "uranium.tests", parent);
      this.shows = shows;
   }

   @Override
   protected Screen vanilla() {
      return new PlainPage(this);
   }

   @Override
   protected Arrangement content() {
      List<Act> acts = Arrays.stream(Act.values()).filter(actx -> actx.isShow() == this.shows).toList();
      List<Widget> rows = new ArrayList<>();
      rows.add(
         this.shows
            ? Make.link("uranium.shows.all", "uranium.shows.all", () -> DeveloperPage.play(this, acts))
            : Make.link("uranium.tests.all", "uranium.tests.all", () -> DeveloperPage.play(this, acts))
      );

      for (Act act : acts) {
         rows.add(Make.withTip(new Link(act.key(), Words.ours(act.key()), () -> DeveloperPage.play(this, List.of(act))), act.key()));
      }

      return new Rows(rows);
   }
}
