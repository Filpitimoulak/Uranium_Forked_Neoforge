package dev.uranium.generation;

import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;

/** A Perlin noise that can use {@link NoiseColumns}. */
public interface ColumnNoise {
	/** Below this size of a slice it is quicker to work out each sample on its own. */
	int WORTH_IT = 16;

	/** @param columns with all heights already set */
	void uranium$add(NoiseColumns columns, DensityBuffer buffer, DensityVolume volume, double xzScale, float amplitude);
}
