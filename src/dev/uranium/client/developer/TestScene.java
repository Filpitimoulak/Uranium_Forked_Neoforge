package dev.uranium.client.developer;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * A place in the test world that is worth looking at, and when.
 *
 * @param world   the dimension
 * @param weather clear or rain
 * @param shows   what to look for there, in a few words
 */
public record TestScene(String name, String world, double x, double y, double z, float yaw, float pitch, int time, String weather, String shows) {
	private static final String FILE = "/assets/uranium/developer/scenes.json";
	private static List<TestScene> all = List.of();

	public static List<TestScene> all() {
		if (all.isEmpty()) {
			try (InputStream stream = TestScene.class.getResourceAsStream(FILE)) {
				all = List.of(new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), TestScene[].class));
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}

		return all;
	}

	public static TestScene named(String name) {
		return all().stream().filter(scene -> scene.name.equals(name)).findFirst().orElseThrow();
	}

	/** What it belongs to: everything that starts with the same word is about the same place. */
	public String group() {
		return this.name.substring(0, this.name.contains("-") ? this.name.indexOf('-') : this.name.length());
	}

	/** For example "Village Evening". */
	public String title() {
		return Arrays.stream(this.name.split("-")).map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1)).collect(Collectors.joining(" "));
	}
}
