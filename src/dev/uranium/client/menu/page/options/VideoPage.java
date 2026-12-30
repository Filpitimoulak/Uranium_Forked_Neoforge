package dev.uranium.client.menu.page.options;

import dev.uranium.client.menu.page.Make;
import dev.uranium.client.menu.page.MenuStyle;
import dev.uranium.client.menu.page.Swap;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.Slider;
import dev.uranium.client.menu.widget.Widget;
import dev.uranium.client.view.SmoothEdges;
import dev.uranium.client.view.Fullbright;
import dev.uranium.client.view.GuiSize;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.resources.language.I18n;
import org.jspecify.annotations.Nullable;

public final class VideoPage extends SettingsPage {
   private static final int UNLIMITED = 260;
   private Textures before = Textures.now();

   public VideoPage(@Nullable Screen parent) {
      super("uranium.video", "options.videoTitle", parent);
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
               "uranium.video.render_distance",
               this.options.renderDistance(),
               Settings.Scale.whole(this.options.renderDistance()),
               Settings.counted("uranium.video.chunks", this.options.renderDistance())
            )
      );
      rows.add(
         this.settings
            .slider(
               "uranium.video.framerate",
               this.options.framerateLimit(),
               Settings.Scale.whole(10, 260, 10),
               frames -> frames < 260.0
                  ? Settings.counted("uranium.video.fps", this.options.framerateLimit()).apply(frames)
                  : Words.afterColon(Settings.gameText(this.options.framerateLimit(), 260))
            )
      );
      rows.add(this.settings.slider("uranium.video.brightness", this.options.gamma(), Settings.Scale.percent(5), VideoPage::brightness));
      rows.add(
         Make.toggle("uranium.video.fullbright", "uranium.video.fullbright", Fullbright::isOn, Fullbright::turn)
            .lockedBecause(() -> Fullbright.isAvailable() ? "" : Words.ours("uranium.disabled_in_optimizations"))
      );
      rows.add(Make.toggle("uranium.quality.smooth_edges", "uranium.quality.smooth_edges", SmoothEdges::isOn, SmoothEdges::turn));
      rows.add(this.guiSize());
      rows.add(
         this.settings
            .cycle("uranium.video.graphics", this.options.graphicsPreset(), List.of(GraphicsPreset.FAST, GraphicsPreset.FANCY, GraphicsPreset.FABULOUS))
      );
      rows.add(this.settings.toggle("uranium.video.vsync", this.options.enableVsync()));
      rows.add(this.settings.toggle("uranium.video.fullscreen", this.options.fullscreen()));
      rows.add(
         Make.cycle(
            "uranium.video.style",
            "uranium.video.style",
            () -> List.of(true, false),
            MenuStyle::isUraniumChosen,
            uranium -> Swap.changeStyle(uranium, this.parent),
            uranium -> Words.ours(uranium ? "uranium.video.style.uranium" : "uranium.video.style.minecraft")
         )
      );
      rows.add(this.link("uranium.quality.land", "uranium.quality.land", () -> new LandPage(this)));
      rows.add(this.link("uranium.quality.sky", "uranium.quality.sky", () -> new SkyPage(this)));
      rows.add(this.link("uranium.video.performance", "debug.options.profile.performance", PerformancePage::presetName, () -> new PerformancePage(this)));
      rows.add(this.link("uranium.video.details", "options.video.quality.header", () -> new QualityPage(this)));
      if (FabricLoader.getInstance().isModLoaded("iris")) {
         rows.add(
            Make.cycle(
                  "uranium.video.shaders",
                  "uranium.video.shaders",
                  () -> List.of(false),
                  () -> false,
                  value -> {
                  },
                  value -> Words.ours("uranium.video.shaders.not_supported")
               )
               .lockedBecause(() -> Words.ours("uranium.video.shaders.why"))
         );
      }

      if (Sodium.find() != null) {
         rows.add(this.link("uranium.video.sodium", "uranium.video.sodium", () -> Sodium.screen(this)));
      }
   }

   private Widget guiSize() {
      if (!GuiSize.isAvailable()) {
         return this.settings.cycle("uranium.video.gui_scale", this.options.guiScale());
      }

      GuiSizeSlider size = new GuiSizeSlider();
      return Make.withTip(
         new Slider("uranium.video.gui_scale", Words.of("uranium.video.gui_scale", "options.guiScale"), size.steps(), size), "uranium.video.gui_scale"
      );
   }

   private static String brightness(double percent) {
      return percent < 0.5 ? I18n.get("options.gamma.min") : (percent > 99.5 ? I18n.get("options.gamma.max") : Settings.percent(percent));
   }

   @Override
   public void added() {
      this.before = Textures.now();
      super.added();
   }

   @Override
   public void removed() {
      GuiSize.save();
      super.removed();
      Textures.applyChanges(this.before);
   }
}
