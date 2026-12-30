package dev.uranium.distant;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/**
 * Which lists of trees are shown in the order of fixed trees, as the real chunks have them. Every piece of the two finest levels asks here, so that both sides of a border draw the same trees:
 * the exact ones where the list is in here, those of any other world where it isn't yet. It grows one stage after the other, see TreeStages. Nobody changes one that was given away.
 */
public final class ExactLists {
   public static final ExactLists NONE = new ExactLists(new LongOpenHashSet());
   private final LongOpenHashSet places;

   private ExactLists(LongOpenHashSet places) {
      this.places = places;
   }

   public ExactLists with(LongOpenHashSet more) {
      LongOpenHashSet places = this.places.clone();
      places.addAll(more);
      return new ExactLists(places);
   }

   public ExactLists with(ExactLists more) {
      return this.with(more.places);
   }

   public ExactLists without(LongOpenHashSet less) {
      LongOpenHashSet places = this.places.clone();
      places.removeAll(less);
      return new ExactLists(places);
   }

   public boolean has(int x, int z) {
      return this.places.contains(place(x, z));
   }

   public int size() {
      return this.places.size();
   }

   /** Which lists of a piece are exact, a bit for each. */
   public int mask(int level, int tileX, int tileZ) {
      int wide = wide(level);
      int mask = 0;

      for (int i = 0; i < wide * wide; i++) {
         mask |= this.has((tileX << level) - 1 + i / wide, (tileZ << level) - 1 + i % wide) ? 1 << i : 0;
      }

      return mask;
   }

   /** The mask of a piece that has all trees of the real chunks. */
   public static int all(int level) {
      return (1 << wide(level) * wide(level)) - 1;
   }

   /** How many lists reach a piece, to a side: its own and one around them. */
   public static int wide(int level) {
      return (1 << level) + 2;
   }

   public static long place(int x, int z) {
      return (long)x << 32 | z & 4294967295L;
   }

   public static int x(long place) {
      return (int)(place >> 32);
   }

   public static int z(long place) {
      return (int)place;
   }
}
