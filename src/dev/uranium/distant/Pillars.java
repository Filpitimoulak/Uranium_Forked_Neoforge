package dev.uranium.distant;

import java.util.Arrays;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.BlockColumn;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.SurfaceExtensions;
import org.jspecify.annotations.Nullable;

final class Pillars implements BlockColumn {
   private final SurfaceExtensions game;
   private final int minY;
   private final int height;
   private final int sea;
   private final BlockState fluid;
   private final BlockState[] ice = new BlockState[6];
   private int iceTop;

   Pillars(SurfaceExtensions game, int minY, int height, int sea, BlockState fluid) {
      this.game = game;
      this.minY = minY;
      this.height = height;
      this.sea = sea;
      this.fluid = fluid;
   }

   int badlands(Holder<Biome> biome, int blockX, int blockZ, int ground, boolean wet) {
      if (!biome.is(Biomes.ERODED_BADLANDS)) {
         return ground;
      }

      NoiseColumn column = new NoiseColumn(this.minY, this.height);
      column.setSolid(ground);
      if (wet) {
         column.setFluid(this.sea - 1, this.fluid);
      }

      this.game.extendErodedBadlands(column, blockX, blockZ);
      return column.findTopSolidBlockY();
   }

   boolean iceberg(Holder<Biome> biome, int blockX, int blockZ, int highest) {
      if (!biome.is(Biomes.FROZEN_OCEAN) && !biome.is(Biomes.DEEP_FROZEN_OCEAN)) {
         return false;
      }

      this.iceTop = -32768;
      this.game.extendFrozenOcean(highest + 1, biome.value(), this, blockX, blockZ, highest + 1);
      return this.iceTop != -32768;
   }

   int iceTop() {
      return this.iceTop;
   }

   // The game lets icebergs reach as far below the sea as above it, and 7 blocks more.
   int iceBottom() {
      return 2 * this.sea - this.iceTop - 8;
   }

   BlockState ice(int below) {
      BlockState block = this.ice[below];
      return block == null ? Blocks.PACKED_ICE.defaultBlockState() : block;
   }

   @Override
   public BlockState getBlock(int blockY) {
      return NoiseColumn.AIR;
   }

   @Override
   public void setBlock(int blockY, @Nullable BlockState state) {
      if (this.iceTop == -32768) {
         this.iceTop = blockY;
         Arrays.fill(this.ice, null);
      }

      if (this.iceTop - blockY < this.ice.length) {
         this.ice[this.iceTop - blockY] = state;
      }
   }
}
