package dev.uranium.distant;

import com.mojang.serialization.MapCodec;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import org.jspecify.annotations.Nullable;

final class QuickGround extends ChunkGenerator {
   private final NoiseBasedChunkGenerator game;
   private final DensitySampler guess;
   private final ThreadLocal<LandLattice> lattices;

   QuickGround(NoiseBasedChunkGenerator game, RandomState state) {
      super(game.getBiomeSource());
      NoiseGeneratorSettings settings = game.generatorSettings().value();
      this.game = game;
      this.guess = state.getSampler(settings.noiseRouter().chunkSurfaceLevel());
      this.lattices = ThreadLocal.withInitial(
         () -> new LandLattice(state, settings.noiseRouter(), settings.noiseSettings().minY(), settings.noiseSettings().height())
      );
   }

   @Override
   public int getFirstFreeHeight(int x, int z, Types type, LevelHeightAccessor world, RandomState state) {
      SamplerContext context = SamplerContext.builder().enableCaches().build();
      int top = this.lattices.get().top(context, x, z, (int)Math.floor(this.guess.sampleValue(context, x, 0, z)));
      return top >= this.game.getSeaLevel() && top < world.getMaxY() ? top + 1 : this.game.getFirstFreeHeight(x, z, type, world, state);
   }

   @Override
   public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor world, RandomState state) {
      return this.game.getBaseColumn(x, z, world, state);
   }

   @Override
   public int getSeaLevel() {
      return this.game.getSeaLevel();
   }

   @Override
   public int getMinY() {
      return this.game.getMinY();
   }

   @Override
   public int getGenDepth() {
      return this.game.getGenDepth();
   }

   @Override
   protected MapCodec<? extends ChunkGenerator> codec() {
      return NoiseBasedChunkGenerator.CODEC;
   }

   @Override
   public void spawnOriginalMobs(WorldGenRegion region) {
      throw new UnsupportedOperationException("Only for buildings");
   }

   @Override
   public CompletableFuture<ChunkAccess> buildTerrain(
      ChunkAccess chunk, Blender blender, RandomState state, StructureManager structures, @Nullable WorldGenRegion region, Set<Holder<Biome>> biomes
   ) {
      throw new UnsupportedOperationException("Only for buildings");
   }

   @Override
   public void addDebugScreenInfo(BiConsumer<String, String> facts, RandomState state, BlockPos pos, SamplerContext context) {
   }
}
