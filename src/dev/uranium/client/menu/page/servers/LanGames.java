package dev.uranium.client.menu.page.servers;

import dev.uranium.client.menu.widget.ListEntry;
import dev.uranium.client.menu.widget.Picture;
import dev.uranium.Uranium;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.server.LanServer;
import net.minecraft.client.server.LanServerDetection;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Worlds that somebody in the same network has opened. They call out every few seconds, and the game's detector listens. */
final class LanGames {
	/** Such a world has no ping, because it is only known that it is there. */
	record Game(LanServer server, Picture picture) implements ListEntry.Subject {
		@Override
		public String name() {
			return this.server.getMotd();
		}

		@Override
		public String detail() {
			return I18n.get("lanServer.title");
		}
	}

	private LanServerDetection.LanServerList found = new LanServerDetection.LanServerList();
	private LanServerDetection.@Nullable LanServerDetector detector;
	private int count;

	void listen() {
		this.stop();
		this.found = new LanServerDetection.LanServerList();
		this.count = 0;
		try {
			this.detector = new LanServerDetection.LanServerDetector(this.found);
			this.detector.start();
		} catch (IOException e) {
			Uranium.LOGGER.warn("Cannot look for worlds in the local network: {}", e.toString());
		}
	}

	void stop() {
		if (this.detector != null) {
			this.detector.interrupt();
			this.detector = null;
		}
	}

	/** Null if nothing has changed since the last time. New ones are read out. */
	@Nullable List<LanServer> takeNew(GameNarrator narrator) {
		List<LanServer> servers = this.found.takeDirtyServers();
		if (servers != null) {
			for (LanServer server : servers.subList(Math.min(this.count, servers.size()), servers.size())) {
				Component name = Component.empty().append(Component.translatable("lanServer.title")).append(CommonComponents.SPACE).append(server.getMotd());
				narrator.saySystemQueued(Component.translatable("multiplayer.lan.server_found", name));
			}

			this.count = servers.size();
		}

		return servers;
	}
}
