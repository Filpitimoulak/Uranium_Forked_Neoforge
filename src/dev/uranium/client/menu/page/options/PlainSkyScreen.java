package dev.uranium.client.menu.page.options;

import dev.uranium.client.distant.Haze;
import dev.uranium.client.sky.CloudHeight;
import dev.uranium.client.sky.CloudRange;
import dev.uranium.client.sky.Fog;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Fog and clouds, Minecraft's settings and Uranium's together, in Minecraft's look. Most of them work without distant land too. */
public final class PlainSkyScreen extends PlainSettingsScreen {
   public PlainSkyScreen(@Nullable Screen parent, Options options) {
      super(parent, options, Component.translatable("uranium.quality.sky"));
   }

   @Override
   protected void addOptions() {
      this.heading("uranium.quality.group.fog");
      this.small(this.toggle("uranium.quality.haze", Fog.isOn(), Fog::turn, () -> ""), Setting.ofMinecraft(this.options.improvedFog()));
      this.small(
         this.slider("uranium.quality.distant_haze", Haze.steps(), new DistantSettings.HowHazy(), () -> whyNoLand().isEmpty() ? whyNoFog() : whyNoLand()),
         this.toggle("uranium.quality.boss_fog", Fog.isBossOn(), Fog::turnBoss, PlainSettingsScreen::whyNoFog)
      );
      this.heading("uranium.quality.group.clouds");
      this.small(Setting.ofMinecraft(this.options.cloudStatus()), Setting.ofMinecraft(this.options.cloudRange()));
      // "As in Minecraft" and "As in the World" are too long for half a row.
      this.big(this.slider("uranium.quality.cloud_range", CloudRange.steps(), new DistantSettings.HowFarClouds(), PlainSettingsScreen::whyNoLand));
      this.big(this.slider("uranium.quality.cloud_height", CloudHeight.steps(), new DistantSettings.HowHigh(), () -> ""));
   }
}
