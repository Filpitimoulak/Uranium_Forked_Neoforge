package dev.uranium.client.menu.data;

import org.jspecify.annotations.Nullable;

/** What happens one after the other until the player stands in the world of a server. */
public enum ServerStep {
	FINDING("uranium.loading.finding_server", "connect.connecting"),
	SHAKING_HANDS("uranium.loading.shaking_hands", "connect.negotiating"),
	LOGGING_IN("uranium.loading.logging_in", "connect.authorizing"),
	LOADING_TERRAIN("uranium.loading.loading_terrain", "multiplayer.downloadingTerrain"),
	ALMOST_THERE("uranium.loading.almost_there", "connect.joining");

	private final String key;
	private final String gameKey;

	ServerStep(String key, String gameKey) {
		this.key = key;
		this.gameKey = gameKey;
	}

	public String key() {
		return this.key;
	}

	/** The game's words for the same thing, or something close to it. */
	public String gameKey() {
		return this.gameKey;
	}

	/** Nobody knows how long a step takes. Each one counts the same, and one that has just begun counts half. */
	public double fraction() {
		return (this.ordinal() + 0.5) / values().length;
	}

	/**
	 * @param status    the key of what the game's own screen says
	 * @param connected whether the server has answered
	 * @return null for something the game does not say itself, for example because a mod does
	 */
	public static @Nullable ServerStep of(String status, boolean connected) {
		return switch (status) {
			case "connect.connecting", "connect.transferring" -> connected ? SHAKING_HANDS : FINDING;
			case "connect.negotiating" -> SHAKING_HANDS;
			case "connect.authorizing", "connect.encrypting", "connect.joining" -> LOGGING_IN;
			default -> null;
		};
	}
}
