package dev.uranium.client.timer;

import com.mojang.renderpearl.api.commands.GpuQueryPool;
import java.util.OptionalLong;

/**
 * Times on the graphics card. One mark stands where one pass ends and the next begins, so all passes together are the whole frame and nothing is
 * counted twice. The answers are read four frames later, when the card has long finished: nobody waits for it.
 */
public final class CardMarks implements AutoCloseable {
   static final int FRAMES = 4;
   private final GpuQueryPool pool;
   private final double period;
   private final int unusedBits;
   private final int waiting;

   /** validBits: how many bits of a time the card fills, the others are nothing. waiting: this pass is not work of the card. */
   CardMarks(GpuQueryPool pool, double period, int validBits, int waiting) {
      this.pool = pool;
      this.period = period;
      this.unusedBits = 64 - validBits;
      this.waiting = waiting;
   }

   static int size() {
      return FRAMES * Frame.MARKS;
   }

   /** The last place is kept for the end of the frame. */
   void mark(Frame frame, int slot, int pass, boolean end, Writer writer) {
      if (frame.marks >= Frame.MARKS - (end ? 0 : 1)) {
         frame.tooManyMarks = true;
         return;
      }

      frame.passes[frame.marks] = pass;
      writer.writeTimestamp(this.pool, slot * Frame.MARKS + frame.marks);
      frame.marks++;
   }

   /** False when a time is missing. Then nothing of this frame is used. */
   boolean read(Frame frame, int slot) {
      if (frame.marks < 2 || frame.tooManyMarks) {
         return false;
      }

      OptionalLong[] times = this.pool.getValues(slot * Frame.MARKS, frame.marks);

      for (OptionalLong time : times) {
         if (time.isEmpty()) {
            return false;
         }
      }

      for (int i = 0; i + 1 < frame.marks; i++) {
         // Also right when the card's clock starts again at 0 in between.
         long ticks = times[i + 1].getAsLong() - times[i].getAsLong() << this.unusedBits >> this.unusedBits;
         long nanos = (long)(Math.max(0L, ticks) * this.period);
         int pass = frame.passes[i];
         if (pass >= 0) {
            frame.card[pass] += nanos;
            frame.onCard[pass] = true;
            if (pass != this.waiting) {
               frame.cardTime += nanos;
            }
         }
      }

      frame.measured = true;
      return true;
   }

   @Override
   public void close() {
      this.pool.close();
   }

   public interface Writer {
      void writeTimestamp(GpuQueryPool pool, int index);
   }
}
