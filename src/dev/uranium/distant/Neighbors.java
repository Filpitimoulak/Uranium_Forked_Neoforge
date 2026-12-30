package dev.uranium.distant;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

final class Neighbors {
   private static final int MOST = 512;
   private final Map<Neighbors.Place, Neighbors.Land> known = new LinkedHashMap<Neighbors.Place, Neighbors.Land>(16, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<Neighbors.Place, Neighbors.Land> eldest) {
         return this.size() > 512;
      }
   };

   Neighbors.Land[] around(LandTile tile) {
      int x = Math.floorDiv(tile.x, tile.step * 32);
      int z = Math.floorDiv(tile.z, tile.step * 32);
      Neighbors.Land own = Neighbors.Land.of(tile);
      Neighbors.Land copy = own.copy();
      Neighbors.Land[] around = new Neighbors.Land[9];
      synchronized (this.known) {
         for (int i = 0; i < around.length; i++) {
            around[i] = this.known.get(new Neighbors.Place(tile.level, x + i / 3 - 1, z + i % 3 - 1));
         }

         this.known.put(new Neighbors.Place(tile.level, x, z), copy);
      }

      around[4] = own;
      return around;
   }

   record Land(short[] ground, short[] water, @Nullable BlockState[] top, int[] below, @Nullable Holder<Biome>[] biome) {
      static Neighbors.Land of(LandTile tile) {
         return new Neighbors.Land(tile.ground, tile.water, tile.top, tile.below, tile.biome);
      }

      private Neighbors.Land copy() {
         return new Neighbors.Land(
            (short[])this.ground.clone(),
            (short[])this.water.clone(),
            (BlockState[])this.top.clone(),
            (int[])this.below.clone(),
            (Holder<Biome>[])this.biome.clone()
         );
      }
   }

   private record Place(int level, int x, int z) {
   }
}
