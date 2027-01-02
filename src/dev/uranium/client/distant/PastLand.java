package dev.uranium.client.distant;

import dev.uranium.Uranium;
import dev.uranium.mixin.UraniumMixinPlugin;
import java.io.IOException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Instant Replay Jumps. In a replay: finished land as it was at other moments, so that nothing has to be made again after a jump in time to one of them. Only the render thread uses it. */
public final class PastLand {
   private static final String NAME = "distant.replay_jumps";
   public static final boolean USUALLY_ON = false;
   private static volatile boolean on = UraniumMixinPlugin.states().choices().get(NAME, USUALLY_ON);
   private static final long MOST_BYTES = Math.min(256L << 20, Runtime.getRuntime().maxMemory() / 16L);

   /** signature: see KnownLand. */
   private record Moment(long key, long signature) {
   }

   private final Map<Moment, LandWorkers.Finished> land = new LinkedHashMap<>(256, 0.75F, true);
   private long bytes;

   public static boolean isOn() {
      return on;
   }

   public static void turn(boolean on) {
      if (on != PastLand.on) {
         PastLand.on = on;

         try {
            UraniumMixinPlugin.states().choices().set(NAME, on, USUALLY_ON);
         } catch (IOException e) {
            Uranium.LOGGER.error("Could not save the choice for jumps in a replay", e);
         }
      }
   }

   void forget() {
      this.land.clear();
      this.bytes = 0L;
   }

   void keep(LandWorkers.Finished piece, long signature) {
      LandWorkers.Finished before = this.land.put(new Moment(piece.key(), signature), piece);
      this.bytes += bytes(piece) - (before == null ? 0L : bytes(before));

      for (Iterator<LandWorkers.Finished> oldest = this.land.values().iterator(); this.bytes > MOST_BYTES && oldest.hasNext();) {
         this.bytes -= bytes(oldest.next());
         oldest.remove();
      }
   }

   LandWorkers.@Nullable Finished get(long key, long signature) {
      return this.land.get(new Moment(key, signature));
   }

   private static long bytes(LandWorkers.Finished piece) {
      return 200L + 8L * (piece.quads().count() + piece.quads().extra());
   }
}
