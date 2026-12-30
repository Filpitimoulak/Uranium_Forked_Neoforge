package dev.uranium.client.distant;

import dev.uranium.distant.ExactLists;
import dev.uranium.distant.LandView;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * With fixed trees: the trees of the real chunks take the place of the guessed ones stage by stage. A stage is a number of lists beside each other, see ExactLists. All pieces that these lists
 * reach are made once more, those at the edge with exact trees on one side and guessed ones on the other, and they come into the picture together. So no crown is cut where the two meet.
 */
final class TreeStages {
   /**
    * So many lists in the first stage, so that the trees next to the player come soon. Each one after it may have as many as there are already, so each reaches about 1.4 times as far as the one
    * before: pieces at an edge are made twice, and with stages of one size there are more and more of them.
    */
   private static final int FEWEST = Math.max(9, Integer.getInteger("uranium.distant.tree_stage", 64));
   static final int MOST = Math.max(FEWEST, Integer.getInteger("uranium.distant.tree_stage_most", 512));
   /** With Ultra Trees in a flight: a larger stage would be over only when the player is there already. */
   static final int IN_FLIGHT = Math.min(MOST, 2 * FEWEST);
   /** So long a stage should take, in milliseconds. The first one far away took 52 seconds in a game, and nothing changed in the picture until then. */
   private static final long PACE = Long.getLong("uranium.distant.tree_stage_ms", 6500L);
   /** Smaller ones would only make pieces at edges again and again. */
   private static final int LEAST = Math.min(32, FEWEST);
   /**
    * In milliseconds. If nothing has arrived for so long and only a few are missing, what is there is shown: one piece that doesn't come must not hold up all others. It follows by itself, and the
    * next stages don't wait for it.
    */
   static final long LONGEST = 5000L;
   static final long LONGEST_ULTRA = 20000L;
   /** After so long without a new piece it ends however many are missing. They can have failed for good. */
   static final long LONGEST_OF_ALL = 30000L;
   /** So few of them: one in twenty, or two. If more are missing, they only wait behind other land. */
   private static final int FEW = 20;

   /** For tests: a line in the log for each stage. */
   static final boolean TELLS = Boolean.getBoolean("uranium.distant.tell_stages");

   private static final boolean OVERLAPS = !"false".equals(System.getProperty("uranium.distant.tree_stages_overlap"));

   private TreeStages() {
   }

   /** So many lists the next stage may have at most, after this one, which is over. */
   static int most(Stage stage, int most, long now) {
      if (stage.added == 0 || stage.begunAt == 0L) {
         // Nothing new in it says nothing about lists.
         return most;
      }

      long took = Math.max(1L, now - stage.begunAt);
      // One that took too long is followed by a smaller one. A quick one never is: the last one of the trees close by has three lists, and then those far away began with the smallest stage.
      return took > PACE ? (int)Math.clamp(stage.added * PACE / took, LEAST, most) : stage.added < most ? most : (int)Math.clamp(stage.added * PACE / took, most, Math.min(MOST, 2L * most));
   }

   /** Which pieces of a stage that is over have not come. */
   static LongOpenHashSet late(Stage stage, Long2ObjectOpenHashMap<LandPiece> pieces) {
      LongOpenHashSet late = new LongOpenHashSet();

      for (long key : stage.keys) {
         LandPiece piece = pieces.get(key);
         if (piece != null && !stage.held.containsKey(key) && piece.exactMask != mask(stage.lists, key)) {
            late.add(key);
         }
      }

      for (long key : stage.gone) {
         LandPiece piece = pieces.get(key);
         if (piece != null && !stage.held.containsKey(key) && piece.exactMask != ExactLists.all(LandView.level(key))) {
            late.add(key);
         }
      }

      return late;
   }

   /** redraw: the pieces that come together, those closest first. tier: how urgent, see LandChoice. */
   static final class Stage {
      volatile ExactLists lists;
      /** What was exact in the picture when it began. */
      final ExactLists before;
      long[] keys;
      /** Never changed, only replaced: the workers read it, too. */
      volatile LongOpenHashSet redraw;
      /** Those of them that aren't drawn yet, so nobody waits for them. They are not in keys. */
      final LongOpenHashSet expected = new LongOpenHashSet();
      final int tier;
      /** How many lists are new in it. */
      final int added;
      /** Those that did not come in time before. They are asked for again, but nobody waits for them. */
      final LongOpenHashSet late;
      /** Only the render thread has these: what has arrived, and is on the graphics card already. */
      final Long2ObjectOpenHashMap<LandPiece> held = new Long2ObjectOpenHashMap<>();
      /** With Ultra Trees: what did not come in time, so the others are shown without the lists that reach it, see shrink. */
      final LongOpenHashSet gone = new LongOpenHashSet();
      /** With Ultra Trees so long is waited for the last few: a crown beside land without trees is cut off. */
      volatile long patience = LONGEST;
      /** Begun or joined under Ultra Trees: pieces that aren't drawn can wait in it. Only the render thread has it. */
      boolean isUltra;
      /** It has been shown, or given up. A choice that was begun before may still know it. */
      boolean isOver;
      long movedAt;
      long begunAt;
      final Long2ObjectOpenHashMap<String> others = new Long2ObjectOpenHashMap<>();

      Stage(ExactLists before, ExactLists lists, LongArrayList keys, int tier, int added, LongOpenHashSet late) {
         this.before = before;
         this.lists = lists;
         this.keys = keys.toLongArray();
         this.redraw = new LongOpenHashSet(keys);
         this.tier = tier;
         this.added = added;
         this.late = late;
      }

      /** So much of it is there that the threads would soon have nothing to do for it. Then the one after it begins, or each stage would end with a time in which they wait. */
      boolean isEnding() {
         return OVERLAPS && 2 * this.held.size() >= this.keys.length;
      }

      /** Whether other work waits for it. Not for one that only has pieces that did not come before: if they failed for good, it would begin again and again. */
      boolean isMoving(long now) {
         if (this.movedAt != 0L && now - this.movedAt >= LONGEST) {
            return false;
         }

         for (long key : this.keys) {
            if (!this.late.contains(key)) {
               return true;
            }
         }

         return false;
      }

      /** When somebody has to ask again whether it is done, if nothing arrives until then. */
      long lookAt(long now) {
         long since = this.movedAt == 0L ? now : this.movedAt;
         return now - since <= this.patience ? since + this.patience + 1L : Math.max(now + 1000L, since + LONGEST_OF_ALL + 1L);
      }

      /** Land is missing in the picture, so nothing is made for it. That time doesn't count. */
      void rest(long now) {
         if (this.movedAt != 0L) {
            this.movedAt = now;
         }
      }

      /** The one before it is shown: from now on the time counts. */
      void follow(long now) {
         this.begunAt = this.movedAt = now;
      }

      /** Whether this piece waits here until the others are there, too. One that was begun before the stage, or grew alone, has other trees, so it doesn't count. */
      boolean takes(long key, int exactMask) {
         return this.redraw.contains(key) && exactMask == mask(this.lists, key);
      }

      /** Pieces that are new in the place of this stage since it began. Without them their neighbors would come with trees, and they not. */
      void join(LongArrayList more) {
         if (more.isEmpty()) {
            return;
         }

         LongArrayList all = new LongArrayList(this.keys);
         LongOpenHashSet redraw = this.redraw.clone();

         for (long key : more) {
            if (redraw.add(key) | this.expected.remove(key)) {
               all.add(key);
            }
         }

         this.keys = all.toLongArray();
         this.redraw = redraw;
      }

      /** Pieces that this stage reaches and that wait to be drawn until it is over. */
      void expect(LongArrayList more) {
         LongOpenHashSet redraw = null;

         for (long key : more) {
            if (!this.redraw.contains(key)) {
               redraw = redraw == null ? this.redraw.clone() : redraw;
               redraw.add(key);
               this.expected.add(key);
            }
         }

         this.redraw = redraw == null ? this.redraw : redraw;
      }

      /**
       * With Ultra Trees, when the time is over: the stage goes on without the lists that reach the missing pieces, or crowns would be cut at their edges. Only their neighbors are made again, and
       * the lists for those are there. Gives back what had arrived with too many trees, or null if everything is to be shown as it is.
       */
      @Nullable List<LandPiece> shrink(Long2ObjectOpenHashMap<LandPiece> pieces, LongOpenHashSet alive, long now) {
         LongOpenHashSet less = new LongOpenHashSet();
         boolean isLess = false;

         for (long key : this.keys) {
            LandPiece piece = pieces.get(key);
            if (piece == null || !alive.contains(key) || this.held.containsKey(key) || this.late.contains(key) || piece.exactMask == mask(this.lists, key)) {
               continue;
            }

            this.gone.add(key);
            isLess = true;
            int level = LandView.level(key);
            int wide = ExactLists.wide(level);

            for (int i = 0; i < wide * wide; i++) {
               int x = (LandView.tileX(key) << level) - 1 + i / wide;
               int z = (LandView.tileZ(key) << level) - 1 + i % wide;
               if (this.lists.has(x, z) && !this.before.has(x, z)) {
                  less.add(ExactLists.place(x, z));
               }
            }
         }

         if (!isLess) {
            return null;
         }

         this.lists = this.lists.without(less);
         List<LandPiece> dropped = new ArrayList<>();
         LongArrayList left = new LongArrayList();

         for (long key : this.keys) {
            LandPiece piece = pieces.get(key);
            int mask = mask(this.lists, key);
            LandPiece waits = this.held.get(key);
            if (waits != null && waits.exactMask != mask) {
               dropped.add(this.held.remove(key));
               waits = null;
            }

            if (waits != null || piece != null && !this.gone.contains(key) && piece.exactMask != mask) {
               left.add(key);
            }
         }

         this.keys = left.toLongArray();
         LongOpenHashSet redraw = new LongOpenHashSet(left);

         for (long key : this.expected) {
            LandPiece waits = this.held.get(key);
            if (waits != null && waits.exactMask != mask(this.lists, key)) {
               dropped.add(this.held.remove(key));
               waits = null;
            }

            if (waits != null) {
               redraw.add(key);
            }
         }

         this.expected.retainAll(redraw);
         this.redraw = redraw;
         this.movedAt = now;
         return dropped;
      }

      /** alive: those of the pieces that are still shown. */
      boolean isDone(LongOpenHashSet alive, long now) {
         if (this.movedAt == 0L) {
            this.movedAt = this.begunAt = now;
         }

         int missing = 0;
         int late = 0;

         for (long key : this.keys) {
            if (alive.contains(key) && !this.held.containsKey(key)) {
               if (this.late.contains(key)) {
                  late++;
               } else {
                  missing++;
               }
            }
         }

         if (missing == 0 && (late == 0 || !this.held.isEmpty())) {
            return true;
         }

         return now - this.movedAt > (missing <= Math.max(2, this.keys.length / FEW) ? this.patience : LONGEST_OF_ALL);
      }
   }

   static int mask(ExactLists lists, long key) {
      return lists.mask(LandView.level(key), LandView.tileX(key), LandView.tileZ(key));
   }

   /** What this piece will show when the running stage is over. */
   static int maskAfter(@Nullable Stage running, LandPiece piece) {
      return running != null && running.redraw.contains(piece.key) ? mask(running.lists, piece.key) : piece.exactMask;
   }

   /**
    * The lists that are exact in the picture now. Not simply all there ever were: after a jump back to a place all its pieces would lack nothing but their turn, and come as one stage that takes
    * a minute. What a piece shows as exact stays so, whatever the ones beside it have.
    */
   private static ExactLists shown(List<LandPiece> pieces) {
      LongOpenHashSet places = new LongOpenHashSet();

      for (LandPiece piece : pieces) {
         int level = LandView.level(piece.key);
         int wide = ExactLists.wide(level);

         for (int left = piece.exactMask; left != 0; left &= left - 1) {
            int i = Integer.numberOfTrailingZeros(left);
            places.add(ExactLists.place((LandView.tileX(piece.key) << level) - 1 + i / wide, (LandView.tileZ(piece.key) << level) - 1 + i % wide));
         }
      }

      return ExactLists.NONE.with(places);
   }

   /**
    * The next stage, or null if none of these pieces lacks anything. wanted: pieces without all exact trees, the most urgent first, all of this tier. shown: all pieces of the two finest levels that
    * are drawn now. real: those whose exact trees count, the same ones without Ultra Trees. most: so many new lists at most. running: the stage that will be shown before this one, or null.
    */
   static @Nullable Stage next(LongArrayList wanted, List<LandPiece> shown, List<LandPiece> real, int tier, LongOpenHashSet late, int most, @Nullable Stage running) {
      ExactLists before = shown(real);
      if (running != null) {
         before = before.with(running.lists);
      }

      LongOpenHashSet more = new LongOpenHashSet();
      LongOpenHashSet own = new LongOpenHashSet();

      for (int i = 0; i < wanted.size() && more.size() < Math.min(most, Math.max(before.size(), FEWEST)); i++) {
         long key = wanted.getLong(i);
         int level = LandView.level(key);
         int wide = ExactLists.wide(level);
         own.add(key);

         for (int k = 0; k < wide * wide; k++) {
            int x = (LandView.tileX(key) << level) - 1 + k / wide;
            int z = (LandView.tileZ(key) << level) - 1 + k % wide;
            if (!before.has(x, z)) {
               more.add(ExactLists.place(x, z));
            }
         }
      }

      if (own.isEmpty()) {
         return null;
      }

      ExactLists lists = before.with(more);
      LongArrayList keys = new LongArrayList(own.size());

      for (int i = 0; i < own.size(); i++) {
         keys.add(wanted.getLong(i));
      }

      for (LandPiece piece : shown) {
         // What has these trees already stays, whether all of them are exact or not.
         if (!own.contains(piece.key) && mask(lists, piece.key) != maskAfter(running, piece)) {
            keys.add(piece.key);
         }
      }

      return new Stage(before, lists, keys, tier, more.size(), late);
   }
}
