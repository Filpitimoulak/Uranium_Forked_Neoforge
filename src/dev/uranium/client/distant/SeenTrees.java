package dev.uranium.client.distant;

import dev.uranium.distant.ExactLists;
import dev.uranium.distant.LandPlants;
import dev.uranium.distant.LandView;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.List;

/**
 * With Ultra Trees: in which places of 32 x 32 blocks close by trees have been shown since the player joined or was teleported, real or guessed. No piece without trees comes there any more, see
 * LandChoice.takesTreesAway. It remembers places and not pieces, so it stays the same whichever pieces are drawn there. Only the thread that chooses has it.
 */
final class SeenTrees {
   private static final double FORGOTTEN = UltraTrees.DISTANCE + 2.0 * UltraTrees.AHEAD;
   private final LongOpenHashSet places = new LongOpenHashSet();
   /** Those of them where guessed trees are shown now. A piece without some of its trees never comes there. */
   private final LongOpenHashSet guessed = new LongOpenHashSet();
   /** Until nothing is missing in the picture for the first time. What only fills a place until then has shown nothing. */
   private boolean isArriving = true;
   /** Ultra Trees were off at the last look, and nothing was missing in the picture. */
   boolean wasWhole;

   void clear() {
      this.places.clear();
      this.guessed.clear();
      this.isArriving = true;
   }

   boolean isArriving() {
      return this.isArriving;
   }

   boolean isIn(long key) {
      return isIn(this.places, key);
   }

   boolean isGuessed(long key) {
      return isIn(this.guessed, key);
   }

   private static boolean isIn(LongOpenHashSet places, long key) {
      if (places.isEmpty()) {
         return false;
      }

      int level = LandView.level(key);
      int x = LandView.tileX(key) << level;
      int z = LandView.tileZ(key) << level;

      for (int i = 0; i < 1 << 2 * level; i++) {
         if (places.contains(LandView.key(0, x + (i >> level), z + (i & (1 << level) - 1)))) {
            return true;
         }
      }

      return false;
   }

   /** After each look: what is in the picture now. */
   void look(List<LandPiece> chosen, UltraTrees.Near near, LandChoice choice) {
      this.isArriving &= choice.missingInView > 0;
      this.note(chosen, near, choice);
      if (choice.turn % 16 == 0) {
         for (LongIterator all = this.places.iterator(); all.hasNext(); ) {
            if (near.away(all.nextLong()) >= FORGOTTEN) {
               all.remove();
            }
         }

         this.guessed.retainAll(this.places);
      }
   }

   /** Only what these pieces show, for one look that has just begun. */
   void note(List<LandPiece> chosen, UltraTrees.Near near, LandChoice choice) {
      for (LandPiece piece : chosen) {
         int level = LandView.level(piece.key);
         if (level > LandChoice.WIDEST_KEPT || piece.isBareOfTrees() || piece.shape.count() == 0 || near.away(piece.key) >= FORGOTTEN) {
            continue;
         }

         if (this.isArriving && level > 1 && choice.view.hasParts(choice, piece.key)) {
            continue;
         }

         int x = LandView.tileX(piece.key) << level;
         int z = LandView.tileZ(piece.key) << level;
         int wide = ExactLists.wide(level);
         boolean isGuessed = !piece.withoutTrees && (piece.quick || piece.isGuessed || piece.isLonely || !LandPlants.hasExact(level));

         for (int i = 0; i < 1 << 2 * level; i++) {
            int partX = i >> level;
            int partZ = i & (1 << level) - 1;
            if (isGuessed) {
               this.guessed.add(LandView.key(0, x + partX, z + partZ));
            } else {
               this.guessed.remove(LandView.key(0, x + partX, z + partZ));
            }

            // One that waits for the rest of its trees has only shown those of its lists.
            if (!piece.withoutTrees || LandPlants.hasExact(level) && (piece.exactMask >> (partX + 1) * wide + partZ + 1 & 1) != 0) {
               this.places.add(LandView.key(0, x + partX, z + partZ));
            }
         }
      }
   }
}
