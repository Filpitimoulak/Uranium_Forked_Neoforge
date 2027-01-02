package dev.uranium.client.compat;

import net.minecraft.client.server.IntegratedServer;
import org.jspecify.annotations.Nullable;

/** Flashback plays its replays on a server of its own inside the game. That one knows neither the seed nor the generator of the world that was recorded. */
public final class Flashback {
	private static final @Nullable Class<?> REPLAY_SERVER = find();

	private Flashback() {
	}

	private static @Nullable Class<?> find() {
		try {
			return Class.forName("com.moulberry.flashback.playback.ReplayServer", false, Flashback.class.getClassLoader());
		} catch (ClassNotFoundException e) {
			return null;
		}
	}

	/** Whether this is no world that somebody plays, but a replay. */
	public static boolean isReplay(@Nullable IntegratedServer server) {
		return REPLAY_SERVER != null && REPLAY_SERVER.isInstance(server);
	}
}
