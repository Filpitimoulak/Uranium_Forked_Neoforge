package dev.uranium.client.terrain;

import dev.uranium.client.timer.PassTimers;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import org.jspecify.annotations.Nullable;

public final class PickedSections implements ListChanges.Target {
   private final Predicate<RenderSection> question;
   private final ChangeLog[] logs;
   private final List<UnaryOperator<@Nullable Object>> toSection;
   private final int[] read;
   private final ListChanges listChanges = new ListChanges();
   private boolean usable;
   private Object[] madeFrom = new Object[1024];
   private int count;
   private int[] places = new int[64];
   private int size;
   private int[] lastPlaces = new int[64];
   private int lastSize;
   private int nextLast;
   private Object[] visible = this.madeFrom;
   private final ObjectArrayList<RenderSection> picked = new ObjectArrayList();

   PickedSections(Predicate<RenderSection> question, ChangeLog[] logs, List<UnaryOperator<@Nullable Object>> toSection) {
      this.question = question;
      this.logs = logs;
      this.toSection = toSection;
      this.read = new int[logs.length];
   }

   public PickedSections(Predicate<RenderSection> question) {
      this(question, new ChangeLog[]{ChangeLog.MESHES}, List.of(UnaryOperator.identity()));
   }

   public PickedSections(Predicate<RenderSection> question, ChangeLog log, UnaryOperator<@Nullable Object> toSection) {
      this(question, new ChangeLog[]{ChangeLog.MESHES, log}, List.of(UnaryOperator.identity(), toSection));
   }

   public void forget() {
      this.usable = false;
      Arrays.fill(this.madeFrom, null);
      this.count = 0;
      this.size = 0;
      this.picked.clear();
   }

   public ObjectArrayList<RenderSection> pick(Object[] visible, int count) {
      boolean usable = this.usable && this.readLogs();
      this.usable = false;
      this.visible = visible;
      int[] places = this.lastPlaces;
      this.lastPlaces = this.places;
      this.lastSize = this.size;
      this.places = places;
      this.size = 0;
      this.nextLast = 0;
      if (!usable || !this.listChanges.tell(this.madeFrom, this.count, visible, count, this)) {
         this.size = 0;
         if (PassTimers.ON && this.logs.length > 1) {
            PassTimers.changedSearchedAnew();
         }

         for (int i = 0; i < count; i++) {
            this.add(i);
         }
      }

      if (count > this.madeFrom.length) {
         this.madeFrom = new Object[Math.max(count, this.madeFrom.length * 2)];
      } else if (count < this.count) {
         Arrays.fill(this.madeFrom, count, this.count, null);
      }

      System.arraycopy(visible, 0, this.madeFrom, 0, count);
      this.count = count;
      this.picked.clear();

      for (int i = 0; i < this.size; i++) {
         this.picked.add((RenderSection)visible[this.places[i]]);
      }

      this.visible = this.madeFrom;
      this.usable = true;
      return this.picked;
   }

   private boolean readLogs() {
      this.listChanges.clear();
      boolean possible = true;

      for (int i = 0; i < this.logs.length; i++) {
         ChangeLog log = this.logs[i];
         int next = log.next();

         for (int number = this.read[i]; possible && number != next; number++) {
            Object entry = log.get(number);
            Object section = entry == ChangeLog.UNKNOWN ? null : this.toSection.get(i).apply(entry);
            possible = entry != ChangeLog.UNKNOWN
               && next - number <= 192
               && (section == null || this.listChanges.addChanged(ListChanges.find(this.madeFrom, section, 0, this.count)));
         }

         this.read[i] = next;
      }

      return possible;
   }

   @Override
   public void keep(int from, int to, int count) {
      while (this.nextLast < this.lastSize && this.lastPlaces[this.nextLast] < from) {
         this.nextLast++;
      }

      while (this.nextLast < this.lastSize && this.lastPlaces[this.nextLast] < from + count) {
         this.add(this.lastPlaces[this.nextLast++] - from + to);
      }
   }

   @Override
   public boolean add(int to) {
      if (this.question.test((RenderSection)this.visible[to])) {
         if (this.size == this.places.length) {
            this.places = Arrays.copyOf(this.places, this.size * 2);
         }

         this.places[this.size++] = to;
      }

      return true;
   }
}
