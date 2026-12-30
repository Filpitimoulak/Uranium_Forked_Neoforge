package dev.uranium.generation.surface;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import org.jspecify.annotations.Nullable;

/**
 * A place in a column of solid ground, and how much further down everything that was looked at stays the same. From one block to
 * the next below it, the ground above gets one block deeper, the ground below one block shallower, and the water above stays.
 */
final class Spot {
	/** What the game's own rules look at. */
	final MaterialRuleContext context;
	private final BiomeResolver biomes;

	int y;
	int groundAbove;
	int groundBelow;
	/** The height of the water above, or the smallest number if there is none. */
	int water;
	/** The answers so far are the same for every block from here up to this place. */
	int lowest;
	/** Counts the columns. What is kept for a column is out of date when this has moved on. */
	int column;

	private @Nullable Holder<Biome> biome;
	private int biomeColumn = -1;
	private int biomeHighest;
	private int biomeLowest;

	Spot(MaterialRuleContext context) {
		this.context = context;
		this.biomes = context.biomeGetter;
	}

	/** The answer may be a different one below this height. */
	void sameDownTo(int y) {
		if (y > this.lowest) {
			this.lowest = y;
		}
	}

	Holder<Biome> biome() {
		if (this.biome == null || this.biomeColumn != this.column || this.y > this.biomeHighest || this.y < this.biomeLowest) {
			this.biome = this.biomes.getBiome(this.context.blockX(), this.y, this.context.blockZ());
			this.biomeColumn = this.column;
			this.biomeHighest = this.y;
			this.biomeLowest = this.biomes instanceof ChunkAccess chunk ? lowestWith(this.biome, chunk, this.context.blockX() & 15, this.y, this.context.blockZ() & 15) : this.y;
		}

		this.sameDownTo(this.biomeLowest);
		return this.biome;
	}

	private static int lowestWith(Holder<Biome> biome, ChunkAccess chunk, int x, int y, int z) {
		if (chunk.isOutsideBuildHeight(y)) {
			return y;
		}

		int lowest = y;
		while (lowest > chunk.getMinY()) {
			int next = lowest - 1;
			PalettedContainerRO<Holder<Biome>> section = chunk.getSection(chunk.getSectionIndex(next)).getBiomes();
			if (section.get(x, next & 15, z) != biome) {
				return lowest;
			}

			// Most sections have only one biome.
			lowest = section.bitsPerEntry() == 0 ? next & ~15 : next;
		}

		// The game asks for the lowest block when a place is below the world.
		return Integer.MIN_VALUE;
	}
}
