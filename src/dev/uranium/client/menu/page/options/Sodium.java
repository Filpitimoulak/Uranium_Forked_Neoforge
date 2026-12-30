package dev.uranium.client.menu.page.options;

import dev.uranium.Uranium;
import java.lang.reflect.Field;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** The settings of Sodium that have a place in our pages. All others are on its own page. */
final class Sodium {
	private static final String ID = "sodium";
	private static final String GUI = "net.caffeinemc.mods.sodium.client.gui.";

	private final Object options;
	private final Object performance;

	private Sodium() throws ReflectiveOperationException {
		this.options = Class.forName("net.caffeinemc.mods.sodium.client.SodiumClientMod").getMethod("options").invoke(null);
		this.performance = this.options.getClass().getField("performance").get(this.options);
	}

	static @Nullable Sodium find() {
		return OtherMods.ask(ID, Sodium::new);
	}

	static @Nullable Screen screen(Screen parent) {
		return OtherMods.ask(ID, () -> (Screen) Class.forName(GUI + "VideoSettingsScreen").getMethod("createScreen", Screen.class).invoke(null, parent));
	}

	/** One of its performance settings. */
	@Nullable Value<Boolean> flag(String name) {
		return OtherMods.ask(ID, () -> new Value<>(this.performance.getClass().getField(name), Boolean.class));
	}

	/** When it builds a chunk again that has changed. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	@Nullable Value<Enum> chunkUpdates() {
		return OtherMods.ask(ID, () -> new Value<>(this.performance.getClass().getField("chunkBuildDeferMode"), Enum.class));
	}

	/** Its own words for a value. */
	static String nameOf(Enum<?> value) {
		String name = OtherMods.ask(ID, () -> ((Component) value.getClass().getMethod("getLocalizedName").invoke(value)).getString());
		return name == null ? value.name() : name;
	}

	/** One field of its settings. */
	final class Value<T> {
		private final Field field;
		private final Class<T> type;

		private Value(Field field, Class<T> type) throws ReflectiveOperationException {
			this.field = field;
			this.type = type;
			field.get(Sodium.this.performance); // Fails here and not later if something is different.
		}

		T get() {
			try {
				return (T) this.field.get(Sodium.this.performance);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}

		T[] all() {
			return (T[]) this.field.getType().getEnumConstants();
		}

		/** Saves it too, and shows it in the world at once, as its own page does. */
		void set(T value) {
			try {
				this.field.set(Sodium.this.performance, value);
				Sodium.this.options.getClass().getMethod("writeToDisk", Sodium.this.options.getClass()).invoke(null, Sodium.this.options);
			} catch (ReflectiveOperationException e) {
				Uranium.LOGGER.warn("Could not save the settings of Sodium", e);
			}

			Minecraft game = Minecraft.getInstance();
			if (game.level != null) {
				game.levelRenderer.clearVisibleSections();
			}
		}
	}
}
