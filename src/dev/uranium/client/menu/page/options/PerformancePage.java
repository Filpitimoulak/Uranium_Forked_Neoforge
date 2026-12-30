package dev.uranium.client.menu.page.options;

import dev.uranium.client.menu.page.Make;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.Cycle;
import dev.uranium.client.menu.widget.Widget;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.server.level.ParticleStatus;
import org.jspecify.annotations.Nullable;

final class PerformancePage extends SettingsPage {
   private Presets presets;

   PerformancePage(Screen parent) {
      super("uranium.performance", "debug.options.profile.performance", parent);
   }

   @Override
   protected Screen vanilla() {
      return new VideoSettingsScreen(this.parent, this.minecraft, this.options);
   }

   private static Presets presets() {
      Options options = Minecraft.getInstance().options;
      Sodium sodium = Sodium.find();
      List<Presets.Part<?>> parts = new ArrayList<>();
      if (sodium == null) {
         parts.add(part(options.prioritizeChunkUpdates(), PrioritizeChunkUpdates.NONE, PrioritizeChunkUpdates.PLAYER_AFFECTED, PrioritizeChunkUpdates.NEARBY));
      } else {
         add(parts, sodium.chunkUpdates());
         add(parts, sodium.flag("animateOnlyVisibleTextures"));
      }

      parts.add(part(options.entityDistanceScaling(), 0.75, 1.0, 2.0));
      parts.add(part(options.biomeBlendRadius(), 0, 2, 5));
      parts.add(part(options.particles(), ParticleStatus.MINIMAL, ParticleStatus.DECREASED, ParticleStatus.ALL));
      parts.add(part(options.entityShadows(), false, true, true));
      parts.add(part(options.inactivityFpsLimit(), InactivityFpsLimit.AFK, InactivityFpsLimit.AFK, InactivityFpsLimit.MINIMIZED));
      EntityCulling culling = EntityCulling.find();
      if (culling != null) {
         parts.add(new Presets.Part<>(culling::isOn, culling::set, List.of(true, true, true)));
      } else if (sodium != null) {
         add(parts, sodium.flag("useEntityCulling"));
      }

      return new Presets(parts, 3);
   }

   @SafeVarargs
   private static <T> Presets.Part<T> part(OptionInstance<T> option, T... values) {
      return new Presets.Part<>(option::get, option::set, List.of(values));
   }

   private static <T> void add(List<Presets.Part<?>> parts, Sodium.@Nullable Value<T> value) {
      if (value != null) {
         T on = (T)(value.get() instanceof Boolean ? Boolean.TRUE : null);
         parts.add(new Presets.Part<>(value::get, value::set, on == null ? Arrays.asList(value.all()) : List.of(on, on, on)));
      }
   }

   static String presetName() {
      return switch (presets().current()) {
         case 0 -> Words.of("uranium.performance.preset.fps", "options.graphics.fast");
         case 1 -> Words.of("uranium.performance.preset.balanced", "options.graphics.fancy");
         case 2 -> Words.of("uranium.performance.preset.quality", "options.graphics.fabulous");
         default -> Words.of("uranium.performance.preset.custom", "options.graphics.custom");
      };
   }

   private Cycle preset() {
      return Make.withTip(new Cycle("uranium.performance.preset", Words.of("uranium.performance.preset", "options.graphics.preset"), new Cycle.Setting() {
         @Override
         public String text() {
            return PerformancePage.presetName();
         }

         @Override
         public boolean isOff() {
            return false;
         }

         @Override
         public void step(int direction) {
            PerformancePage.this.settings.finish();
            PerformancePage.this.presets.step(direction);
            PerformancePage.this.options.save();
         }
      }), "uranium.performance.preset");
   }

   @Override
   protected void addRows(List<Widget> rows) {
      this.presets = presets();
      Sodium sodium = Sodium.find();
      Cycle sodiumUpdates = sodium == null ? null : sodiumUpdates(sodium.chunkUpdates());
      rows.add(sodiumUpdates != null ? sodiumUpdates : this.settings.cycle("uranium.performance.chunk_updates", this.options.prioritizeChunkUpdates()));
      rows.add(
         this.settings
            .slider(
               "uranium.performance.entity_distance",
               this.options.entityDistanceScaling(),
               Settings.Scale.number(0.5, 5.0, 0.25),
               times -> Settings.percent(times * 100.0)
            )
      );
      rows.add(
         this.settings
            .slider(
               "uranium.performance.biome_blend",
               this.options.biomeBlendRadius(),
               Settings.Scale.whole(this.options.biomeBlendRadius()),
               PerformancePage::biomeBlend
            )
      );
      rows.add(this.settings.cycle("uranium.performance.particles", this.options.particles()));
      rows.add(this.settings.toggle("uranium.performance.entity_shadows", this.options.entityShadows()));
      rows.add(this.inactivity());
      this.addCulling(rows, sodium);
      Sodium.Value<Boolean> animations = sodium == null ? null : sodium.flag("animateOnlyVisibleTextures");
      if (animations != null) {
         rows.add(Make.toggle("uranium.performance.animations", "sodium.options.animate_only_visible_textures.name", animations::get, animations::set));
      }

      rows.add(this.preset());
   }

   private void addCulling(List<Widget> rows, @Nullable Sodium sodium) {
      EntityCulling mod = EntityCulling.find();
      Sodium.Value<Boolean> own = sodium == null ? null : sodium.flag("useEntityCulling");
      if (mod != null) {
         rows.add(Make.toggle("uranium.performance.entity_culling", "uranium.performance.entity_culling", mod::isOn, mod::set));
      } else if (own != null) {
         rows.add(Make.toggle("uranium.performance.entity_culling", "sodium.options.use_entity_culling.name", own::get, own::set));
      }
   }

   private static @Nullable Cycle sodiumUpdates(final Sodium.@Nullable Value<Enum> mode) {
      return mode == null
         ? null
         : Make.withTip(
            new Cycle(
               "uranium.performance.chunk_updates",
               Words.of("uranium.performance.chunk_updates", "sodium.options.defer_chunk_updates.name"),
               new Cycle.Setting() {
                  @Override
                  public String text() {
                     return Sodium.nameOf(mode.get());
                  }

                  @Override
                  public boolean isOff() {
                     return false;
                  }

                  @Override
                  public void step(int direction) {
                     mode.set(Make.next(List.of(mode.all()), mode.get(), direction));
                  }
               }
            ),
            "uranium.performance.chunk_updates"
         );
   }

   private static String biomeBlend(double radius) {
      int width = 2 * (int)radius + 1;
      return width == 1 ? Make.off() : width + "x" + width;
   }

   private Widget inactivity() {
      OptionInstance<InactivityFpsLimit> limit = this.options.inactivityFpsLimit();
      return !Words.areOurs()
         ? this.settings.cycle("uranium.performance.inactivity", limit)
         : Make.toggle("uranium.performance.inactivity", "options.inactivityFpsLimit", () -> limit.get() == InactivityFpsLimit.AFK, on -> {
            limit.set(on ? InactivityFpsLimit.AFK : InactivityFpsLimit.MINIMIZED);
            this.options.save();
         });
   }
}
