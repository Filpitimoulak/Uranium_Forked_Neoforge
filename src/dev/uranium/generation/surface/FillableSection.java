package dev.uranium.generation.surface;

import net.minecraft.world.level.block.state.BlockState;

/** A chunk section that can take several blocks of a column at once. */
public interface FillableSection {
	/** @param top the first block that is set, {@code bottom} is the last one */
	void uranium$fill(int x, int top, int bottom, int z, BlockState block);

	/**
	 * To be called when all columns are done. Other mods count along whenever a block is placed. They didn't hear about these, but
	 * they also listen when the game counts a section again.
	 */
	void uranium$finish();
}
