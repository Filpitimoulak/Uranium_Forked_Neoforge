package dev.uranium.client.timer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.PriorityQueue;
import java.util.stream.Collectors;

/** All frames since the last files were written, and the text of these files. */
final class Summary {
   static final int SLOWEST = 50;
   private final PassNames processorNames;
   private final PassNames cardNames;
   private final Spread frames = new Spread();
   private final Spread cardFrames = new Spread();
   private final Spread[] processor = new Spread[PassNames.MOST];
   private final Spread[] card = new Spread[PassNames.MOST];
   private final long[] draws = new long[PassNames.MOST];
   private final long[] commands = new long[PassNames.MOST];
   private final long[] indices = new long[PassNames.MOST];
   private final long[] pipelines = new long[PassNames.MOST];
   private final long[] bytes = new long[PassNames.MOST];
   private final PriorityQueue<Slow> slowest = new PriorityQueue<>(Comparator.comparingLong(Slow::time));
   private final long[] counted = new long[PassTimers.COUNTED.size()];
   /** The processor's passes once more: frames with a game tick, the first one after each, and all others. Place MOST is the whole frame. */
   private final Spread[][] kinds = new Spread[3][PassNames.MOST + 1];
   private boolean tickBefore;
   private long lost;

   Summary(PassNames processorNames, PassNames cardNames) {
      this.processorNames = processorNames;
      this.cardNames = cardNames;
   }

   long count() {
      return this.frames.count();
   }

   void add(Frame frame) {
      this.frames.add(frame.time);

      for (int i = 0; i < this.counted.length; i++) {
         this.counted[i] += frame.counted[i];
      }

      for (int i = 0; i < this.processorNames.count(); i++) {
         if (frame.processor[i] > 0L) {
            add(this.processor, i, frame.processor[i]);
         }
      }

      this.addKind(frame);
      if (frame.measured) {
         this.cardFrames.add(frame.cardTime);

         for (int i = 0; i < this.cardNames.count(); i++) {
            if (frame.onCard[i]) {
               add(this.card, i, frame.card[i]);
               this.draws[i] += frame.draws[i];
               this.commands[i] += frame.commands[i];
               this.indices[i] += frame.indices[i];
               this.pipelines[i] += frame.pipelines[i];
               this.bytes[i] += frame.bytes[i];
            }
         }
      } else {
         this.lost++;
      }

      if (this.slowest.size() < SLOWEST || frame.time > this.slowest.peek().time) {
         if (this.slowest.size() == SLOWEST) {
            this.slowest.poll();
         }

         this.slowest.add(
            new Slow(
               frame.time, frame.measured ? frame.cardTime : -1L, frame.start, frame.end, frame.second, frame.sections, frame.compiled, frame.allBytes(),
               frame.processor.clone(), frame.card.clone(),
               frame.counted.clone()
            )
         );
      }
   }

   private void addKind(Frame frame) {
      boolean tick = false;

      for (int i = 0; i < this.processorNames.count() && !tick; i++) {
         tick = frame.processor[i] > 0L && this.processorNames.name(i).startsWith(PassNames.TICK + ": ");
      }

      Spread[] kind = this.kinds[tick ? 0 : this.tickBefore ? 1 : 2];
      this.tickBefore = tick;
      add(kind, PassNames.MOST, frame.time);

      for (int i = 0; i < this.processorNames.count(); i++) {
         // Also the zeros: a pass that is only there in some frames would look long otherwise.
         add(kind, i, frame.processor[i]);
      }
   }

   /** What a frame with a game tick does longer than the others: medians and means in microseconds. */
   String ticks(String header) {
      StringBuilder text = new StringBuilder(header);
      text.append("# Processor, microseconds. Tick: frames with a game tick. After: the first frame after one. Other: all others.\n");
      text.append("pass,tick median,after median,other median,tick mean,after mean,other mean\n");

      for (int i = -1; i < this.processorNames.count(); i++) {
         int place = i < 0 ? PassNames.MOST : i;
         text.append(i < 0 ? "Whole frame" : name(this.processorNames.name(i)));

         for (int mean = 0; mean < 2; mean++) {
            for (Spread[] kind : this.kinds) {
               Spread spread = kind[place];
               text.append(',').append(spread == null ? "" : micros(mean == 0 ? spread.median() : spread.mean()));
            }
         }

         text.append('\n');
      }

      return text.append("# Frames: ").append(this.frames(0)).append(" with a tick, ").append(this.frames(1)).append(" after one, ").append(this.frames(2)).append(" others\n").toString();
   }

   private long frames(int kind) {
      Spread spread = this.kinds[kind][PassNames.MOST];
      return spread == null ? 0L : spread.count();
   }

   private static void add(Spread[] spreads, int pass, long nanos) {
      if (spreads[pass] == null) {
         spreads[pass] = new Spread();
      }

      spreads[pass].add(nanos);
   }

   /** One line for each pass, those of the processor first, each in the order of a frame. */
   String passes(String header) {
      StringBuilder text = new StringBuilder(header);
      text.append(String.format(Locale.ROOT, "# %d frames, %.1f per second", this.count(), this.count() * 1.0E9 / Math.max(1L, this.frames.sum())));
      if (this.lost > 0L) {
         text.append(", without times of the card: ").append(this.lost);
      }

      text.append("\n# All frames together:");

      for (int i = 0; i < this.counted.length; i++) {
         text.append(i == 0 ? " " : ", ").append(PassTimers.COUNTED.get(i)).append(' ').append(this.counted[i]);
      }

      text.append(
         "\n# Times in microseconds. Slowest 1 %: the mean of the slowest 1 % of the frames that have the pass. Share: of all frames together.\n"
            + "# From draws on: the mean for one frame that has the pass. Indirect commands: at most, the card may leave some out.\n"
            + "where,pass,frames,median,slowest 1 %,slowest 0.1 %,mean,share %,draws,indirect commands,indices or vertices,pipeline changes,upload bytes\n"
      );
      line(text, "processor", "Whole frame", this.frames, this.frames);
      text.append(",,,,,\n");

      for (int i = 0; i < this.processorNames.count(); i++) {
         if (this.processor[i] != null) {
            line(text, "processor", this.processorNames.name(i), this.processor[i], this.frames);
            text.append(",,,,,\n");
         }
      }

      if (this.cardFrames.count() > 0L) {
         line(text, "card", "Whole frame", this.cardFrames, this.cardFrames);
         text.append(",,,,,\n");
      }

      for (int i = 0; i < this.cardNames.count(); i++) {
         if (this.card[i] != null) {
            line(text, "card", this.cardNames.name(i), this.card[i], this.cardFrames);
            double count = this.card[i].count();

            for (long[] numbers : List.of(this.draws, this.commands, this.indices, this.pipelines, this.bytes)) {
               text.append(',').append(number(numbers[i] / count));
            }

            text.append('\n');
         }
      }

      return text.toString();
   }

   private static void line(StringBuilder text, String where, String pass, Spread spread, Spread all) {
      text.append(where).append(',').append(name(pass)).append(',').append(spread.count());

      for (double nanos : new double[]{spread.median(), spread.slowest(0.01), spread.slowest(0.001), spread.mean()}) {
         text.append(',').append(micros(nanos));
      }

      text.append(String.format(Locale.ROOT, ",%.2f", 100.0 * spread.sum() / Math.max(1L, all.sum())));
   }

   /** One line for each of the slowest frames, the worst first. */
   String slowest(String header, List<Garbage.Run> garbage) {
      List<Slow> frames = new ArrayList<>(this.slowest);
      frames.sort(Comparator.comparingLong(Slow::time).reversed());
      List<Integer> processor = used(this.processor);
      List<Integer> card = used(this.card);
      StringBuilder text = new StringBuilder(header);
      text.append("# The ").append(frames.size()).append(" slowest of ").append(this.count()).append(" frames. All passes in microseconds.\n");
      text.append("# The card works on a frame while the processor is already at the next one or two, so a wait there can come from an earlier frame.\n");
      text.append("# Second: since the world was opened. Garbage collection is only known to whole milliseconds.\n");
      text.append("second,frame ms,card ms,game stopped by garbage collection ms,garbage collectors at work,sections built,upload bytes,pipelines compiled");
      PassTimers.COUNTED.forEach(name -> text.append(',').append(name));
      processor.forEach(pass -> text.append(',').append(name("processor: " + this.processorNames.name(pass))));
      card.forEach(pass -> text.append(',').append(name("card: " + this.cardNames.name(pass))));
      text.append('\n');

      for (Slow frame : frames) {
         List<Garbage.Run> meanwhile = garbage.stream().filter(run -> run.meets(frame.start, frame.end)).toList();
         double stopped = meanwhile.stream().filter(Garbage.Run::stopsTheGame).mapToDouble(run -> run.within(frame.start, frame.end)).sum();
         text.append(String.format(Locale.ROOT, "%.4f,%.3f,", frame.second, frame.time / 1.0E6));
         text.append(frame.card < 0L ? "" : String.format(Locale.ROOT, "%.3f", frame.card / 1.0E6));
         text.append(String.format(Locale.ROOT, ",%.0f,", stopped));
         text.append(name(meanwhile.stream().map(Garbage.Run::collector).distinct().sorted().collect(Collectors.joining(" + "))));
         text.append(',').append(frame.sections).append(',').append(frame.bytes).append(',').append(frame.compiled);

         for (int count : frame.counted) {
            text.append(',').append(count);
         }

         processor.forEach(pass -> text.append(',').append(micros(frame.processor[pass])));
         card.forEach(pass -> text.append(',').append(frame.card < 0L ? "" : micros(frame.cards[pass])));
         text.append('\n');
      }

      return text.toString();
   }

   private static List<Integer> used(Spread[] spreads) {
      List<Integer> used = new ArrayList<>();

      for (int i = 0; i < spreads.length; i++) {
         if (spreads[i] != null) {
            used.add(i);
         }
      }

      return used;
   }

   private static String micros(double nanos) {
      return String.format(Locale.ROOT, "%.2f", nanos / 1000.0);
   }

   private static String number(double value) {
      return value == Math.rint(value) ? Long.toString((long)value) : String.format(Locale.ROOT, "%.1f", value);
   }

   /** Names of other mods can have anything in them. */
   private static String name(String name) {
      return name.contains(",") || name.contains("\"") || name.contains("\n") ? '"' + name.replace("\"", "\"\"").replace('\n', ' ') + '"' : name;
   }

   private record Slow(
      long time, long card, double start, double end, double second, long sections, long compiled, long bytes, long[] processor, long[] cards, int[] counted
   ) {
   }
}
