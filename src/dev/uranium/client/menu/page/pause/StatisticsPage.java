package dev.uranium.client.menu.page.pause;

import dev.uranium.client.menu.data.Amounts;
import dev.uranium.client.menu.layout.Arrangement;
import dev.uranium.client.menu.layout.Columns;
import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.Fact;
import dev.uranium.client.menu.widget.Heading;
import dev.uranium.client.menu.widget.MenuItem;
import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatType;
import net.minecraft.stats.Stats;
import net.minecraft.stats.StatsCounter;

public final class StatisticsPage extends Page {
   private static final String UNKNOWN = "...";
   private static final int DAMAGE = 10;
   private final StatsCounter numbers = this.minecraft.player.getStats();
   private boolean known;

   StatisticsPage(Screen parent) {
      super("uranium.statistics", "gui.stats", parent);
   }

   @Override
   protected Screen vanilla() {
      return new StatsScreen(this.parent, this.numbers);
   }

   @Override
   protected Arrangement content() {
      Locale locale = Words.locale();
      IntFunction<String> count = number -> Amounts.number(number, locale);
      IntFunction<String> damage = number -> Amounts.number(number / 10, locale);
      return new Columns(
         List.of(
            new Heading(Words.of("uranium.statistics.general", "stat.generalButton")),
            this.fact(Words.of("uranium.statistics.time", "stat.minecraft.play_time"), Stats.PLAY_TIME, ticks -> Amounts.time(ticks, locale)),
            this.fact(Words.of("uranium.statistics.walked", "stat.minecraft.walk_one_cm"), Stats.WALK_ONE_CM, way -> Amounts.distance(way, locale)),
            this.fact(Words.of("uranium.statistics.jumps", "stat.minecraft.jump"), Stats.JUMP, count),
            this.fact(Words.of("uranium.statistics.slept", "stat.minecraft.sleep_in_bed"), Stats.SLEEP_IN_BED, count),
            this.fact(Words.of("uranium.statistics.deaths", "stat.minecraft.deaths"), Stats.DEATHS, count)
         ),
         List.of(
            new Heading(Words.of("uranium.statistics.combat", "stat.mobsButton")),
            this.fact(Words.of("uranium.statistics.kills", "stat.minecraft.mob_kills"), Stats.MOB_KILLS, count),
            this.fact(Words.of("uranium.statistics.dealt", "stat.minecraft.damage_dealt"), Stats.DAMAGE_DEALT, damage),
            this.fact(Words.of("uranium.statistics.taken", "stat.minecraft.damage_taken"), Stats.DAMAGE_TAKEN, damage),
            new Heading(Words.of("uranium.statistics.items", "stat.itemsButton")),
            this.fact(Words.of("uranium.statistics.mined", "stat_type.minecraft.mined"), () -> this.sum(Stats.BLOCK_MINED, locale)),
            this.fact(Words.of("uranium.statistics.crafted", "stat_type.minecraft.crafted"), () -> this.sum(Stats.ITEM_CRAFTED, locale))
         ),
         18
      );
   }

   private Fact fact(String label, Identifier what, IntFunction<String> format) {
      return this.fact(label, () -> format.apply(this.numbers.getValue(Stats.CUSTOM.get(what))));
   }

   private Fact fact(String label, Supplier<String> text) {
      return new Fact(label, this.known ? text.get() : "...");
   }

   private <T> String sum(StatType<T> type, Locale locale) {
      long sum = 0L;

      for (Stat<T> stat : type) {
         sum += this.numbers.getValue(stat);
      }

      return Amounts.number(sum, locale);
   }

   @Override
   protected List<MenuItem> footer() {
      return List.of(
         new MenuItem("done", CommonComponents.GUI_DONE.getString(), () -> this.goBack()),
         new MenuItem("all", Words.of("uranium.statistics.all", "gui.stats"), () -> this.open(new StatsScreen(this, this.numbers)))
      );
   }

   @Override
   public void added() {
      super.added();
      this.menu.focusQuietly("done");
      this.minecraft.getConnection().send(new ServerboundClientCommandPacket(Action.REQUEST_STATS));
   }

   public void refresh() {
      this.known = true;
      this.rebuild();
   }
}
