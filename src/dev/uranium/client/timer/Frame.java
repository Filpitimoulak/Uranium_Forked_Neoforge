package dev.uranium.client.timer;

import java.util.Arrays;

/** Everything about one frame. The frames are used again and again. */
final class Frame {
   static final int MARKS = 512;
   /** For each pass of the processor and of the card, in nanoseconds. */
   final long[] processor = new long[PassNames.MOST];
   final long[] card = new long[PassNames.MOST];
   final boolean[] onCard = new boolean[PassNames.MOST];
   /** For each pass of the card. */
   final long[] draws = new long[PassNames.MOST];
   final long[] commands = new long[PassNames.MOST];
   final long[] indices = new long[PassNames.MOST];
   final long[] pipelines = new long[PassNames.MOST];
   final long[] bytes = new long[PassNames.MOST];
   /** Which pass begins at each mark. */
   final int[] passes = new int[MARKS];
   int marks;
   boolean tooManyMarks;
   /** The card's times are there. */
   boolean measured;
   boolean counts;
   long time;
   long cardTime;
   /** Milliseconds since Java started, as the garbage collector counts them. */
   double start;
   double end;
   double second;
   long sections;
   long compiled;
   /** What came and went in this frame, in the order of PassTimers.COUNTED. */
   final int[] counted = new int[PassTimers.COUNTED.size()];

   void clear() {
      Arrays.fill(this.processor, 0L);
      Arrays.fill(this.card, 0L);
      Arrays.fill(this.onCard, false);
      Arrays.fill(this.draws, 0L);
      Arrays.fill(this.commands, 0L);
      Arrays.fill(this.indices, 0L);
      Arrays.fill(this.pipelines, 0L);
      Arrays.fill(this.bytes, 0L);
      Arrays.fill(this.counted, 0);
      this.marks = 0;
      this.tooManyMarks = false;
      this.measured = false;
      this.counts = false;
      this.time = 0L;
      this.cardTime = 0L;
      this.sections = 0L;
      this.compiled = 0L;
   }

   long allBytes() {
      return Arrays.stream(this.bytes).sum();
   }
}
