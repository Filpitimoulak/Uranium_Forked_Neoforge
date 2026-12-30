package dev.uranium.distant;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;

/** Where it is cold enough for snow and ice. */
final class Snow {
	/** The game's limit. */
	private static final float COLD = 0.15F;
	/** What a biome has at least that is not cold itself. Patches in a frozen ocean are as warm as this. */
	private static final float WARM = 0.2F;
	/** Up to this many blocks above the sea it is as warm as at the sea. */
	private static final int LOW = 17;
	/** How much colder each block above that is, and by how many blocks the game's noise can move that. */
	private static final float COLDER = 0.05F / 40;
	private static final int NOISE = 9;

	private Snow() {
	}

	/**
	 * The same as {@link Biome#coldEnoughToSnow}. The game remembers its last answers, but far land never asks twice, and in most
	 * places there is nothing to work out.
	 */
	static boolean falls(Biome biome, BlockPos pos, int sea) {
		int high = pos.getY() - sea - LOW;
		float colder = high > 0 ? (high + NOISE) * COLDER : 0;
		return Math.min(biome.getBaseTemperature(), WARM) - colder < COLD && biome.coldEnoughToSnow(pos, sea);
	}
}
