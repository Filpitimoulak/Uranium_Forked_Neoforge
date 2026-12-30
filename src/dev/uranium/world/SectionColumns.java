package dev.uranium.world;

/** Added to the game's storage of things that are kept per chunk section, such as beds and workplaces. */
public interface SectionColumns {
	/** Everything stored in a chunk, from the bottom up, without the empty sections. Loads the chunk's data if needed. */
	Object[] uranium$sectionsIn(int chunkX, int chunkZ);
}
