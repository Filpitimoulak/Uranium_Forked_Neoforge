package dev.uranium.client.menu.page.developer;

import dev.uranium.client.developer.Testing;
import dev.uranium.client.distant.DistantLand;
import dev.uranium.client.menu.layout.Arrangement;
import dev.uranium.client.menu.layout.Rows;
import dev.uranium.client.menu.page.Make;
import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.PlainPage;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.Widget;
import dev.uranium.client.sky.Fog;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;

final class ViewPage extends Page {
   ViewPage(Screen parent) {
      super("uranium.view", "uranium.view", parent);
   }

   @Override
   protected Screen vanilla() {
      return new PlainPage(this);
   }

   @Override
   protected Arrangement content() {
      List<Widget> rows = new ArrayList<>();
      rows.add(Make.toggle("uranium.view.sky", "uranium.view.sky", Testing::isSkyLoud, Testing::setSkyLoud));
      rows.add(Make.toggle("uranium.quality.haze", "uranium.quality.haze", Fog::isOn, Fog::turn));
      if (DistantLand.isAvailable()) {
         rows.add(Make.toggle("uranium.view.detail", "uranium.view.detail", Testing::showsDetail, Testing::showDetail));
         rows.add(Make.toggle("uranium.view.still", "uranium.view.still", Testing::isLandStill, Testing::holdLand));
         rows.add(Make.toggle("uranium.quality.distant", "uranium.quality.distant", DistantLand::isOn, DistantLand::turn));
      }

      if (DistantLand.isAvailable()) {
         rows.add(Make.link("uranium.view.again", "uranium.view.again", () -> {
            DistantLand.close();
            this.menu.notice(Words.ours("uranium.view.again.done"));
         }));
      }

      rows.add(Make.link("uranium.view.chunks", "uranium.view.chunks", () -> {
         this.minecraft.levelExtractor.allChanged();
         this.menu.notice(Words.ours("uranium.view.chunks.done"));
      }));
      return new Rows(rows);
   }
}
