package dev.uranium.client.menu.data;

import java.util.Arrays;

/** What a world does until the player stands in it. */
public enum WorldStep {
	FINDING_SPAWN("uranium.loading.finding_spawn"),
	BUILDING_TERRAIN("uranium.loading.building_terrain"),
	/** The same as building it, for a world that has been there before. */
	LOADING_TERRAIN("uranium.loading.loading_terrain"),
	GROWING_TREES("uranium.loading.growing_trees"),
	LIGHTING_CHUNKS("uranium.loading.lighting_chunks"),
	ALMOST_THERE("uranium.loading.almost_there");

	/** How much of the work a chunk has behind it, in the order of the game. */
	public enum Chunk {
		NOTHING, TERRAIN, TREES, LIGHT, FINISHED
	}

	private final String key;

	WorldStep(String key) {
		this.key = key;
	}

	public String key() {
		return this.key;
	}

	/**
	 * What most of the chunks around the player are waiting for.
	 *
	 * @param chunks how many chunks have come how far
	 * @param isNew  whether the world is being made right now
	 */
	public static WorldStep of(int[] chunks, boolean isNew) {
		int half = Arrays.stream(chunks).sum() / 2;
		int seen = 0;
		Chunk middle = Chunk.NOTHING;
		for (Chunk state : Chunk.values()) {
			seen += chunks[state.ordinal()];
			if (seen > half) {
				middle = state;
				break;
			}
		}

		return switch (middle) {
			case NOTHING -> isNew ? BUILDING_TERRAIN : LOADING_TERRAIN;
			case TERRAIN -> GROWING_TREES;
			case TREES, LIGHT -> LIGHTING_CHUNKS;
			case FINISHED -> ALMOST_THERE;
		};
	}
}
