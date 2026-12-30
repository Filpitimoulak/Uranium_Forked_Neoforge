package dev.uranium.client.menu.page.skin;

import dev.uranium.client.menu.data.Closet;
import dev.uranium.Uranium;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** All imported skins, or all imported capes, with their pictures. Used by the game's own thread only. */
final class Rack {
	private final Closet closet;
	private final Reader reader;
	/** Null for files that are not there or cannot be read. That is found out once and not again and again. */
	private final Map<String, @Nullable Garment> read = new HashMap<>();

	@FunctionalInterface
	interface Reader {
		Garment read(byte[] png) throws IOException;
	}

	/** Puts something into the closet. This may take a while. */
	@FunctionalInterface
	interface Source {
		String addTo(Closet closet) throws IOException;
	}

	Rack(Closet closet, Reader reader) {
		this.closet = closet;
		this.reader = reader;
	}

	@Nullable Garment get(String name) {
		if (!this.read.containsKey(name)) {
			this.read.put(name, this.read(name));
		}

		return this.read.get(name);
	}

	private @Nullable Garment read(String name) {
		try {
			return this.closet.has(name) ? this.reader.read(this.closet.read(name)) : null;
		} catch (IOException | RuntimeException e) {
			Uranium.LOGGER.warn("Could not read the imported picture {}", name, e);
			return null;
		}
	}

	/** The names of all that can be read. The files are looked at on another thread, the answer comes on the game's own. */
	CompletableFuture<List<String>> names() {
		Set<String> known = Set.copyOf(this.read.keySet());
		return CompletableFuture.supplyAsync(() -> {
			Map<String, @Nullable Garment> found = new HashMap<>();
			List<String> names = this.closet.names();
			for (String name : names) {
				if (!known.contains(name)) {
					found.put(name, this.read(name));
				}
			}

			return Map.entry(names, found);
		}, Util.ioPool()).thenApplyAsync(answer -> {
			answer.getValue().forEach(this.read::putIfAbsent);
			return answer.getKey().stream().filter(name -> this.read.get(name) != null).toList();
		}, Minecraft.getInstance());
	}

	/** Copies a picture and reads it. @return its name, on the game's own thread. A {@link Closet.WrongShapeException} says what is wrong */
	CompletableFuture<String> add(Path picture) {
		return this.add(closet -> closet.add(picture));
	}

	/** Something that is fetched first. */
	CompletableFuture<String> add(Source source) {
		return CompletableFuture.supplyAsync(() -> {
			try {
				String name = source.addTo(this.closet);
				Garment garment = this.read(name);
				if (garment == null) {
					this.closet.remove(name);
					throw new IOException("The picture cannot be read");
				}

				return Map.entry(name, garment);
			} catch (IOException e) {
				throw new CompletionException(e);
			}
		}, Util.ioPool()).thenApplyAsync(added -> {
			this.read.put(added.getKey(), added.getValue());
			return added.getKey();
		}, Minecraft.getInstance());
	}

	void remove(String name) throws IOException {
		this.closet.remove(name);
		this.read.remove(name);
	}
}
