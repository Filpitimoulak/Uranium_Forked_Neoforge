package dev.uranium.distant;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.Aquifer.FluidStatus;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import org.jspecify.annotations.Nullable;

final class LandPools {
   /** Coarser land has water wherever it is lower than the sea: a hollow is smaller than one of its columns, and asking takes longer the wider they are. */
   static final int LAST = 3;
   private static final int LAVA = -54;
   private static final int FLOODED = 8;
   private static final int SURE = 2;
   private static final double EMPTY = -1.0;
   private final Aquifer aquifer;
   private final BlockState water;
   private final int sea;

   private LandPools(Aquifer aquifer, BlockState water, int sea) {
      this.aquifer = aquifer;
      this.water = water;
      this.sea = sea;
   }

   static @Nullable LandPools of(RandomState state, NoiseGeneratorSettings settings, SamplerContext context, LandTile tile) {
      int margin = LandBlocks.margin(tile.level) * tile.step;
      return of(state, settings, context, tile.x - margin, tile.z - margin, 32 * tile.step + 2 * margin);
   }

   private static @Nullable LandPools of(RandomState state, NoiseGeneratorSettings settings, SamplerContext context, int minX, int minZ, int wide) {
      if (settings.aquifers().isEmpty()) {
         return null;
      }

      int sea = settings.seaLevel();
      FluidStatus lava = new FluidStatus(-54, Blocks.LAVA.defaultBlockState());
      FluidStatus water = new FluidStatus(sea, settings.defaultFluid());
      DensityVolume volume = new DensityVolume(
         wide, settings.noiseSettings().height(), wide, minX, settings.noiseSettings().minY(), minZ, 1, 1, 1
      );
      return new LandPools(
         settings.aquifers()
            .get()
            .create(
               state.samplersWithContext(context),
               state.getOrCreateRandomFactory(Identifier.withDefaultNamespace("aquifer")),
               volume,
               (x, y, z) -> y < Math.min(-54, sea) ? lava : water
            ),
         settings.defaultFluid(),
         sea
      );
   }

   static boolean isSea(float guess, int sea) {
      return guess < sea - 8 - 2;
   }

   /** What the game puts where there is no rock. A tunnel has a density of 0: water, air, or nothing, then the rock stays, as a wall beside water. */
   @Nullable BlockState dug(int x, int y, int z, double density) {
      return this.aquifer.computeSubstance(x, y, z, density);
   }

   int top(int x, int z, int ground, boolean carved) {
      for (int y = this.sea - 1; y > ground; y--) {
         BlockState block = this.aquifer.computeSubstance(x, y, z, carved ? 0.0 : -1.0);
         if (block != null && !block.isAir()) {
            return block == this.water ? y : -32768;
         }
      }

      return -32768;
   }

   /**
    * For the few low columns of a wide tile. The game's rules first look at the surface of all the land they are made for, so these are made for small squares,
    * and only where somebody asks. That only decides from which height on they needn't look closer, which is always above the sea for the columns asked for here.
    */
   static final class Squares {
      private static final int SIZE = 32;
      private final RandomState state;
      private final NoiseGeneratorSettings settings;
      private final SamplerContext context;
      private final Long2ObjectOpenHashMap<LandPools> squares = new Long2ObjectOpenHashMap<>();

      Squares(RandomState state, NoiseGeneratorSettings settings, SamplerContext context) {
         this.state = state;
         this.settings = settings;
         this.context = context;
      }

      int top(int x, int z, int ground) {
         if (this.settings.aquifers().isEmpty()) {
            return this.settings.seaLevel() - 1;
         }

         int squareX = Math.floorDiv(x, SIZE);
         int squareZ = Math.floorDiv(z, SIZE);
         long key = (long)squareX << 32 | squareZ & 0xFFFFFFFFL;
         LandPools pools = this.squares.get(key);
         if (pools == null) {
            pools = of(this.state, this.settings, this.context, squareX * SIZE, squareZ * SIZE, SIZE);
            this.squares.put(key, pools);
         }

         return pools.top(x, z, ground, false);
      }
   }
}
