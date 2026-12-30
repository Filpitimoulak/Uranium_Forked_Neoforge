package dev.uranium.client.menu.page.options;

import dev.uranium.client.distant.Haze;
import dev.uranium.client.menu.layout.Arrangement;
import dev.uranium.client.menu.layout.Columns;
import dev.uranium.client.menu.page.Make;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.Heading;
import dev.uranium.client.menu.widget.Widget;
import dev.uranium.client.sky.CloudHeight;
import dev.uranium.client.sky.CloudRange;
import dev.uranium.client.sky.Fog;
import java.util.List;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.gui.screens.Screen;

/** Fog and Clouds: Uranium's settings for them and Minecraft's. */
public final class SkyPage extends SettingsPage {
   private static final int GROUP = 5;

   public SkyPage(Screen parent) {
      super("uranium.quality.sky", "uranium.quality.sky", parent);
   }

   @Override
   protected boolean hasPreviews() {
      return true;
   }

   @Override
   protected Screen vanilla() {
      return new PlainSkyScreen(this.parent, this.options);
   }

   @Override
   protected Arrangement arrange(List<Widget> rows) {
      return new Columns(rows.subList(0, GROUP), rows.subList(GROUP, rows.size()), Columns.SETTINGS);
   }

   @Override
   protected void addRows(List<Widget> rows) {
      rows.add(new Heading(Words.ours("uranium.quality.group.fog")));
      rows.add(Make.toggle("uranium.quality.haze", "uranium.quality.haze", Fog::isOn, Fog::turn));
      rows.add(this.settings.toggle("uranium.quality.fog", this.options.improvedFog()));
      rows.add(
         LandRows.slider("uranium.quality.distant_haze", Haze.steps(), new DistantSettings.HowHazy())
            .lockedBecause(() -> DistantSettings.whyLocked().isEmpty() ? DistantSettings.whyNoFog() : DistantSettings.whyLocked())
      );
      rows.add(Make.toggle("uranium.quality.boss_fog", "uranium.quality.boss_fog", Fog::isBossOn, Fog::turnBoss).lockedBecause(DistantSettings::whyNoFog));
      rows.add(new Heading(Words.ours("uranium.quality.group.clouds")));
      rows.add(this.settings.cycle("uranium.video.clouds", this.options.cloudStatus(), CloudStatus.OFF));
      rows.add(
         this.settings
            .slider(
               "uranium.quality.cloud_distance",
               this.options.cloudRange(),
               Settings.Scale.whole(2, 128, 2),
               Settings.counted("uranium.video.chunks", this.options.cloudRange())
            )
      );
      rows.add(LandRows.slider("uranium.quality.cloud_range", CloudRange.steps(), new DistantSettings.HowFarClouds()).lockedBecause(DistantSettings::whyLocked));
      rows.add(LandRows.slider("uranium.quality.cloud_height", CloudHeight.steps(), new DistantSettings.HowHigh()));
   }
}
