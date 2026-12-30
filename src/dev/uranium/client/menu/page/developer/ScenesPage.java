package dev.uranium.client.menu.page.developer;

import dev.uranium.client.developer.TestScene;
import dev.uranium.client.menu.layout.Arrangement;
import dev.uranium.client.menu.layout.Rows;
import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.PlainPage;
import dev.uranium.client.menu.widget.Link;
import dev.uranium.client.menu.widget.Widget;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;

final class ScenesPage extends Page {
   ScenesPage(Screen parent) {
      super("uranium.scenes", "uranium.scenes", parent);
   }

   @Override
   protected Screen vanilla() {
      return new PlainPage(this);
   }

   @Override
   protected Arrangement content() {
      List<Widget> rows = new ArrayList<>();

      for (TestScene scene : TestScene.all()) {
         rows.add(new Link("scene." + scene.name(), scene.title(), () -> DeveloperPage.visit(this, scene)).withTip(scene.shows()));
      }

      return new Rows(rows);
   }
}
