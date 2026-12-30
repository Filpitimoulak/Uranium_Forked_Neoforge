package dev.uranium.client.timer;

import java.util.Arrays;
import java.util.function.Supplier;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.profiling.metrics.MetricCategory;

/**
 * Listens to the sections of the game's own profiler on the render thread. They are there with and without Uranium's parts. The clock is only read
 * where one pass ends and another begins.
 */
final class ProcessorSections implements ProfilerFiller {
   private final Step root = new Step(null, PassNames.LOOP, PassTimers.PROCESSOR, PassNames::processor);
   private final Step[] interrupted = new Step[16];
   private final int[] interruptedInside = new int[16];
   private Step[] own = new Step[PassNames.MOST];
   private int depth;
   private Step step = this.root;
   /** How many sections deep inside one that is not taken apart. */
   private int inside;
   private int pass = this.root.pass;
   private long since = System.nanoTime();
   private long[] times;

   ProcessorSections(long[] times) {
      this.times = times;
   }

   String passName() {
      return this.step.name;
   }

   int pass() {
      return this.step.pass;
   }

   /** Everything until now belongs to the frame before. */
   void next(long now, long[] times) {
      this.times[this.pass] += now - this.since;
      this.since = now;
      this.times = times;
   }

   private void go(Step step) {
      this.step = step;
      if (step.pass != this.pass) {
         long now = System.nanoTime();
         this.times[this.pass] += now - this.since;
         this.since = now;
         this.pass = step.pass;
      }
   }

   /** A pass that the game has no section for. */
   void enter(String name) {
      if (this.depth < this.interrupted.length) {
         this.interrupted[this.depth] = this.step;
         this.interruptedInside[this.depth] = this.inside;
         int pass = PassTimers.PROCESSOR.number(name);
         if (this.own[pass] == null) {
            this.own[pass] = new Step(this.root, name, PassTimers.PROCESSOR, PassNames::processor);
         }

         this.inside = 0;
         this.go(this.own[pass]);
      }

      this.depth++;
   }

   void leave() {
      if (this.depth > 0 && --this.depth < this.interrupted.length) {
         this.inside = this.interruptedInside[this.depth];
         this.go(this.interrupted[this.depth]);
      }
   }

   @Override
   public void startTick() {
      Arrays.fill(this.interrupted, null);
      this.depth = 0;
      this.inside = 0;
      this.go(this.root);
   }

   @Override
   public void endTick() {
      this.startTick();
   }

   @Override
   public void push(String name) {
      if (this.inside > 0 || this.step.onePiece) {
         this.inside++;
      } else {
         this.go(this.step.below(name));
      }
   }

   @Override
   public void push(Supplier<String> name) {
      if (this.inside > 0 || this.step.onePiece) {
         this.inside++;
      } else {
         this.go(this.step.below(name.get()));
      }
   }

   @Override
   public void pop() {
      if (this.inside > 0) {
         this.inside--;
      } else if (this.step.above != null) {
         this.go(this.step.above);
      }
   }

   @Override
   public void popPush(String name) {
      if (this.inside == 0 && this.step.above != null) {
         // Without a stop in the pass above.
         this.step = this.step.above;
         this.push(name);
      }
   }

   @Override
   public void popPush(Supplier<String> name) {
      if (this.inside == 0 && this.step.above != null) {
         this.step = this.step.above;
         this.push(name);
      }
   }

   @Override
   public void markForCharting(MetricCategory category) {
   }

   @Override
   public void incrementCounter(String name, int amount) {
   }

   @Override
   public void incrementCounter(Supplier<String> name, int amount) {
   }
}
