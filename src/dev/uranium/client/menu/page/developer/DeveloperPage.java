package dev.uranium.client.menu.page.developer;

import dev.uranium.client.developer.Act;
import dev.uranium.client.developer.Developer;
import dev.uranium.client.developer.DeveloperKeys;
import dev.uranium.client.developer.Director;
import dev.uranium.client.developer.Overlay;
import dev.uranium.client.developer.Report;
import dev.uranium.client.developer.TestScene;
import dev.uranium.client.developer.TestWorld;
import dev.uranium.client.distant.DistantLand;
import dev.uranium.client.menu.layout.Arrangement;
import dev.uranium.client.menu.layout.Rows;
import dev.uranium.client.menu.page.ConfirmPage;
import dev.uranium.client.menu.page.Make;
import dev.uranium.client.menu.page.MenuStyle;
import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.PlainPage;
import dev.uranium.client.menu.page.Swap;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.page.options.OptionsPage;
import dev.uranium.client.menu.widget.Slider;
import dev.uranium.client.menu.widget.Widget;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import org.jspecify.annotations.Nullable;

public final class DeveloperPage extends Page {
   private static final float[] SPEEDS = new float[]{0.5F, 1.0F, 2.0F, 3.0F, 5.0F, 10.0F, 20.0F, 50.0F, 100.0F, 200.0F, 500.0F, 1000.0F};

   public DeveloperPage(@Nullable Screen parent) {
      super("uranium.developer", "uranium.developer", parent);
   }

   @Override
   protected Screen vanilla() {
      return new PlainPage(this);
   }

   @Override
   protected Arrangement content() {
      List<Widget> rows = new ArrayList<>();
      rows.add(Make.toggle("uranium.developer.times", "uranium.developer.times", Overlay::showsTimes, Overlay::showTimes));
      if (DistantLand.isAvailable()) {
         rows.add(Make.toggle("uranium.developer.land", "uranium.developer.land", Overlay::showsLand, Overlay::showLand));
      }

      if (Developer.canChangeSpeed()) {
         rows.add(flySpeed());
      }

      rows.add(Make.link("uranium.shows", "uranium.shows", () -> this.open(new ActsPage(this, true))));
      rows.add(Make.link("uranium.tests", "uranium.tests", () -> this.open(new ActsPage(this, false))));
      rows.add(Make.link("uranium.scenes", "uranium.scenes", () -> this.open(new ScenesPage(this))));
      rows.add(Make.link("uranium.view", "uranium.view", () -> this.open(new ViewPage(this))));
      if (!Director.results().isEmpty()) {
         rows.add(Make.link("uranium.results", "uranium.results", () -> this.open(new ResultsPage(this))));
      }

      if (this.parent == null || !this.parent.getClass().getPackageName().equals("dev.uranium.client.menu.page.options")) {
         rows.add(Make.link("uranium.developer.options", "uranium.developer.options", () -> this.open(MenuStyle.isUranium() ? new OptionsPage(this) : new OptionsScreen(this, this.minecraft.options))));
      }

      rows.add(Make.link("uranium.developer.report", "uranium.developer.report", () -> {
         this.minecraft.keyboardHandler.setClipboard(Report.text());
         this.menu.notice(Words.ours("uranium.developer.report.copied"));
      }));
      return new Rows(rows);
   }

   private static Slider flySpeed() {
      final int last = SPEEDS.length - 1;
      return Make.withTip(new Slider("uranium.developer.speed", Words.of("uranium.developer.speed", "uranium.developer.speed"), last, new Slider.Setting() {
         @Override
         public double fraction() {
            int best = 0;

            for (int i = 1; i <= last; i++) {
               if (Math.abs(Math.log(DeveloperPage.SPEEDS[i] / Developer.flySpeed())) < Math.abs(Math.log(DeveloperPage.SPEEDS[best] / Developer.flySpeed()))) {
                  best = i;
               }
            }

            return (double)best / last;
         }

         @Override
         public void set(double fraction) {
            Developer.setFlySpeed(DeveloperPage.SPEEDS[(int)Math.round(fraction * last)]);
         }

         @Override
         public String text() {
            float times = Developer.flySpeed();
            return (times < 1.0F ? String.format(Locale.ROOT, "%.1f", times) : String.valueOf(Math.round(times))) + "x";
         }
      }), "uranium.developer.speed");
   }

   static void play(Page page, List<Act> acts) {
      start(page, () -> Act.play(acts, () -> Minecraft.getInstance().gui.setScreen(Swap.fitting(new ResultsPage(null)))));
   }

   static void visit(Page page, TestScene scene) {
      start(page, () -> DeveloperKeys.visit(scene));
   }

   private static void start(Page page, Runnable action) {
      if (Minecraft.getInstance().level != null && !TestWorld.isOpen()) {
         Minecraft.getInstance()
            .gui
            .setScreen(
               Swap.fitting(new ConfirmPage(
                  new ConfirmPage.Question(
                     "uranium.leave", "uranium.leave", Words.ours("uranium.leave.name"), Words.ours("uranium.leave.sentence"), Words.ours("uranium.leave.yes")
                  ),
                  page,
                  action
               ))
            );
      } else {
         action.run();
      }
   }
}
