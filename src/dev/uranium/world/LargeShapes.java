package dev.uranium.world;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Implemented by chunk sections. Most blocks stay inside their own cube, but a fence reaches half a block higher, so the game
 * also looks at every block around a moving mob. A section that knows it has no such block saves all of that looking.
 */
public interface LargeShapes {
	/** False only when no block in this section can matter to something that does not touch the block's own cube. */
	boolean uranium$mayReachOut();

	static boolean mayReachOut(LevelChunkSection section) {
		return section instanceof LargeShapes remembered ? remembered.uranium$mayReachOut() : section.maybeHas(LargeShapes::reachesOut);
	}

	/** The blocks the game looks for outside the box itself. */
	static boolean reachesOut(BlockState state) {
		return state.hasLargeCollisionShape() || state.is(Blocks.MOVING_PISTON);
	}
}
