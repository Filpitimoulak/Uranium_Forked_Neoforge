package dev.uranium.client.menu.page.options;

import dev.uranium.client.menu.page.Make;
import dev.uranium.client.menu.page.Swap;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.Slider;
import dev.uranium.client.menu.widget.Widget;
import java.util.List;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.resources.language.I18n;

/** What stands under Advanced in the video settings: Minecraft's own settings that few change. */
final class QualityPage extends SettingsPage {
   private Textures before = Textures.now();

   QualityPage(Screen parent) {
      super("uranium.details", "options.video.quality.header", parent);
   }

   @Override
   protected boolean hasPreviews() {
      return true;
   }

   @Override
   protected Screen vanilla() {
      return new VideoSettingsScreen(this.parent, this.minecraft, this.options);
   }

   @Override
   protected void addRows(List<Widget> rows) {
      rows.add(
         this.settings
            .slider(
               "uranium.video.simulation_distance",
               this.options.simulationDistance(),
               Settings.Scale.whole(this.options.simulationDistance()),
               Settings.counted("uranium.video.chunks", this.options.simulationDistance())
            )
      );
      rows.add(
         this.settings
            .slider(
               "uranium.quality.weather_distance",
               this.options.weatherRadius(),
               Settings.Scale.whole(this.options.weatherRadius()),
               Settings.counted("uranium.quality.blocks", this.options.weatherRadius())
            )
      );
      rows.add(this.settings.toggle("uranium.quality.smooth_lighting", this.options.ambientOcclusion()));
      rows.add(this.settings.toggle("uranium.quality.leaves", this.options.cutoutLeaves()));
      rows.add(
         this.settings.slider("uranium.quality.mipmaps", this.options.mipmapLevels(), Settings.Scale.whole(this.options.mipmapLevels()), QualityPage::mipmaps)
      );
      rows.add(this.textureFiltering());
      rows.add(this.settings.toggle("uranium.video.view_bobbing", this.options.bobView()));
      rows.add(this.settings.toggle("uranium.video.vignette", this.options.vignette()));
      rows.add(this.settings.cycle("uranium.video.attack_indicator", this.options.attackIndicator(), AttackIndicatorStatus.OFF));
      rows.add(this.settings.toggle("uranium.quality.transparency", this.options.improvedTransparency()));
      rows.add(
         this.link("uranium.performance.optimizations", "uranium.performance.optimizations", Optimizations::summary, () -> new OptimizationsPage(this))
      );
      rows.add(this.link("uranium.quality.more", "options.videoTitle", () -> Swap.original(new VideoSettingsScreen(this, this.minecraft, this.options))));
   }

   private static String mipmaps(double levels) {
      return levels == 0.0 ? Make.off() : (levels == 4.0 && Words.areOurs() ? I18n.get("uranium.quality.mipmaps.most") : String.valueOf((int)levels));
   }

   private Slider textureFiltering() {
      return Make.withTip(
         new Slider(
            "uranium.quality.filtering",
            Words.of("uranium.quality.filtering", "options.textureFiltering"),
            4,
            new Slider.Setting() {
               private int step() {
                  return switch ((TextureFilteringMethod)QualityPage.this.options.textureFiltering().get()) {
                     case NONE -> 0;
                     case RGSS -> 1;
                     case ANISOTROPIC -> 1 + QualityPage.this.options.maxAnisotropyBit().get();
                  };
               }

               @Override
               public double fraction() {
                  return this.step() / 4.0;
               }

               @Override
               public void set(double fraction) {
                  int step = (int)Math.round(fraction * 4.0);
                  QualityPage.this.options
                     .textureFiltering()
                     .set(step == 0 ? TextureFilteringMethod.NONE : (step == 1 ? TextureFilteringMethod.RGSS : TextureFilteringMethod.ANISOTROPIC));
                  if (step > 1) {
                     QualityPage.this.options.maxAnisotropyBit().set(step - 1);
                  }
               }

               @Override
               public String text() {
                  int step = this.step();
                  return step == 0 ? Make.off() : (step == 1 ? I18n.get("options.textureFiltering.rgss") : (1 << step - 1) + "x");
               }
            }
         ),
         "uranium.quality.filtering"
      );
   }

   @Override
   public void added() {
      this.before = Textures.now();
      super.added();
   }

   @Override
   public void removed() {
      super.removed();
      Textures.applyChanges(this.before);
   }
}
