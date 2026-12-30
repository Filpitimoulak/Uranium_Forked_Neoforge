package dev.uranium.generation.water;

import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;

/** Added to the part of the game that decides where underground water is, so that it can do whole columns. */
public interface ColumnAquifer {
	/** The highest place in a column that isn't air, or -1. */
	int uranium$findTop(DensityVolume volume, int x, int z, float[] densities);

	/** Fills in everything from the bottom up to {@code top}. */
	void uranium$fill(NoiseColumn column, DensityVolume volume, int x, int z, int top, float[] densities);
}
