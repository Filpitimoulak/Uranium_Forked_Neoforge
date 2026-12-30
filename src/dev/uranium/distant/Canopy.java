package dev.uranium.distant;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** What grows on one kind of ground, seen from above: each kind of leaves and how much of all ground it covers. */
final class Canopy {
   static final int ALL = 256;
   final BlockState[] leaves;
   final int[] shares;
   /** What is left for the ground. */
   final int ground;
   /** How often each kind of leaves is seen from the side: a tall crown shows more of itself there than a wide flat one. */
   final int[] sides;
   /** What the crowns stand on, and how much of the side of such a forest it is for somebody who looks down on it a little. */
   final @Nullable BlockState trunk;
   final float trunks;
   /**
    * Whether it counts as leaves, which let the sun through. From the side that is any forest that isn't mostly mushrooms or warts, from above
    * only a closed one: in all others the ground between the trees lies in their shadow, and that takes away as much light as the leaves get.
    */
   final boolean isLeafyAbove;
   final boolean isLeafyBeside;

   private Canopy(BlockState[] leaves, int[] shares, int ground, int[] sides, @Nullable BlockState trunk, float trunks) {
      this.leaves = leaves;
      this.shares = shares;
      this.sides = sides;
      this.ground = ground;
      this.trunk = trunk;
      this.trunks = trunks;
      this.isLeafyAbove = leaves(leaves, shares, ground) > 0.75F;
      this.isLeafyBeside = leaves(leaves, sides, 0) > 0.5F;
   }

   Canopy seen(int[] sides, @Nullable BlockState trunk, float trunks) {
      return new Canopy(this.leaves, this.shares, this.ground, sides, trunk, trunks);
   }

   /** Which of its leaves this is, -1 for none of them. */
   int kind(BlockState block) {
      int kind = this.leaves.length - 1;

      while (kind >= 0 && this.leaves[kind] != block) {
         kind--;
      }

      return kind;
   }

   /** Counted over so many columns. What covers less than a 256th of them is left out. */
   static Canopy of(Map<BlockState, Integer> counts, int columns) {
      List<BlockState> leaves = new ArrayList<>();
      int[] shares = new int[8];
      int ground = ALL;

      while (leaves.size() < shares.length) {
         BlockState most = null;

         for (Map.Entry<BlockState, Integer> entry : counts.entrySet()) {
            most = !leaves.contains(entry.getKey()) && (most == null || entry.getValue() > counts.get(most)) ? entry.getKey() : most;
         }

         int share = most == null ? 0 : counts.get(most) * ALL / columns;
         if (share == 0) {
            break;
         }

         shares[leaves.size()] = share;
         leaves.add(most);
         ground -= share;
      }

      return new Canopy(leaves.toArray(BlockState[]::new), shares, ground, shares, null, 0.0F);
   }

   private static float leaves(BlockState[] leaves, int[] shares, int others) {
      int all = others;
      int light = 0;

      for (int kind = 0; kind < leaves.length; kind++) {
         all += shares[kind];
         light += leaves[kind].is(BlockTags.LEAVES) ? shares[kind] : 0;
      }

      return all == 0 ? 0.0F : (float)light / all;
   }

   static Map<BlockState, Integer> counts() {
      return new IdentityHashMap<>();
   }
}
