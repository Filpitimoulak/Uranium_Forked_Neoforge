package dev.uranium.client.distant;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** In a replay: finished land as it was at other moments, so that nothing has to be made again after a jump in time to one of them. Only the render thread uses it. */
final class PastLand {
   private static final long MOST_BYTES = Math.min(256L << 20, Runtime.getRuntime().maxMemory() / 16L);

   /** signature: see KnownLand. */
   private record Moment(long key, long signature) {
   }

   private final Map<Moment, LandWorkers.Finished> land = new LinkedHashMap<>(256, 0.75F, true);
   private long bytes;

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
