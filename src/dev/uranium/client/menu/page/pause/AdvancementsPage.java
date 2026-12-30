package dev.uranium.client.menu.page.pause;

import dev.uranium.client.menu.data.LastPlayed;
import dev.uranium.client.menu.layout.Arrangement;
import dev.uranium.client.menu.layout.Columns;
import dev.uranium.client.menu.layout.Message;
import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.Fact;
import dev.uranium.client.menu.widget.Heading;
import dev.uranium.client.menu.widget.MenuItem;
import dev.uranium.client.menu.widget.MessageText;
import dev.uranium.client.menu.widget.Widget;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Map.Entry;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.CriterionProgress;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.client.multiplayer.ClientAdvancements.Listener;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.CommonComponents;
import org.jspecify.annotations.Nullable;

final class AdvancementsPage extends Page implements Listener {
   private static final int LATEST = 5;
   private final ClientAdvancements advancements = this.minecraft.player.connection.getAdvancements();

   AdvancementsPage(Screen parent) {
      super("uranium.advancements", "gui.advancements", parent);
   }

   @Override
   protected Screen vanilla() {
      return new AdvancementsScreen(this.advancements, this.parent);
   }

   @Override
   protected Arrangement content() {
      List<Widget> groups = new ArrayList<>();

      for (AdvancementNode root : this.advancements.tree().roots()) {
         root.advancement().display().ifPresent(display -> groups.add(Fact.progress(display.title().getString(), this.progress(root))));
      }

      if (groups.isEmpty()) {
         return new Message(new MessageText(Words.of("uranium.advancements.none", "advancements.empty"), ""), List.of());
      }

      groups.addFirst(new Heading(Words.of("uranium.advancements.progress", "gui.advancements")));
      List<Widget> latest = new ArrayList<>();
      List<AdvancementsPage.Done> done = this.done();
      if (!done.isEmpty()) {
         latest.add(new Heading(Words.of("uranium.advancements.latest", "advancements.toast.task")));
         LastPlayed.Words days = Words.areOurs() ? new LastPlayed.Words(Words.ours("uranium.worlds.today"), Words.ours("uranium.worlds.yesterday")) : null;

         for (AdvancementsPage.Done one : done) {
            latest.add(new Fact(one.name, LastPlayed.text(one.when.toEpochMilli(), ZonedDateTime.now(), Words.locale(), days)));
         }
      }

      return new Columns(groups, latest, 22);
   }

   @Override
   protected List<MenuItem> footer() {
      return List.of(
         new MenuItem("done", CommonComponents.GUI_DONE.getString(), () -> this.goBack()),
         new MenuItem("all", Words.of("uranium.advancements.all", "gui.advancements"), () -> this.open(new AdvancementsScreen(this.advancements, this)))
      );
   }

   @Override
   public void added() {
      super.added();
      this.menu.focusQuietly("done");
      this.advancements.setListener(this);
   }

   @Override
   public void removed() {
      this.advancements.setListener(null);
      super.removed();
   }

   @Override
   public void onAdvancementsUpdated() {
      this.rebuild();
   }

   @Override
   public void onAdvancementsCleared() {
      this.rebuild();
   }

   @Override
   public void onSelectedTabChanged(@Nullable AdvancementHolder selectedTab) {
   }

   private double progress(AdvancementNode root) {
      IntegratedServer server = this.minecraft.getSingleplayerServer();
      AdvancementNode complete = server == null ? null : server.getAdvancements().tree().get(root.holder().id());
      int[] counted = new int[2];
      this.count(complete == null ? root : complete, counted);
      return counted[0] == 0 ? 0.0 : (double)counted[1] / counted[0];
   }

   private void count(AdvancementNode node, int[] counted) {
      if (node.advancement().display().isPresent()) {
         counted[0]++;
         AdvancementHolder known = this.advancements.get(node.holder().id());
         AdvancementProgress progress = known == null ? null : this.advancements.progress().get(known);
         if (progress != null && progress.isDone()) {
            counted[1]++;
         }
      }

      for (AdvancementNode child : node.children()) {
         this.count(child, counted);
      }
   }

   private List<AdvancementsPage.Done> done() {
      List<AdvancementsPage.Done> done = new ArrayList<>();

      for (Entry<AdvancementHolder, AdvancementProgress> entry : this.advancements.progress().entrySet()) {
         AdvancementProgress progress = entry.getValue();
         if (progress.isDone()) {
            Instant when = finished(progress);
            entry.getKey()
               .value()
               .display()
               .filter(display -> when != null)
               .ifPresent(display -> done.add(new AdvancementsPage.Done(display.title().getString(), when)));
         }
      }

      done.sort(Comparator.comparing(AdvancementsPage.Done::when).reversed().thenComparing(AdvancementsPage.Done::name));
      return done.subList(0, Math.min(5, done.size()));
   }

   private static Instant finished(AdvancementProgress progress) {
      Instant last = null;

      for (String criterion : progress.getCompletedCriteria()) {
         CriterionProgress one = Objects.requireNonNull(progress.getCriterion(criterion));
         if (one.getObtained() != null && (last == null || one.getObtained().isAfter(last))) {
            last = one.getObtained();
         }
      }

      return last;
   }

   private record Done(String name, Instant when) {
   }
}
