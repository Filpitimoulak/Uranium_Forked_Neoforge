package dev.uranium.client.view;

import dev.uranium.mixin.UraniumMixinPlugin;
import dev.uranium.module.Choices;
import dev.uranium.Uranium;
import java.io.IOException;

/** Lights every place as if it were next to a lamp. Only what the player sees changes, mobs still spawn where it is really dark. */
public final class Fullbright {
	private static final String NAME = "fullbright";
	private static final Choices CHOICES = UraniumMixinPlugin.states().choices();
	private static boolean on = CHOICES.get(NAME, false);

	private Fullbright() {
	}

	public static boolean isAvailable() {
		return UraniumMixinPlugin.states().isOn("view.fullbright");
	}

	public static boolean isOn() {
		return on && isAvailable();
	}

	/** For a moment only: nothing is saved. */
	public static void use(boolean on) {
		Fullbright.on = on;
	}

	public static void turn(boolean on) {
		use(on);
		try {
			CHOICES.set(NAME, on, false);
		} catch (IOException e) {
			Uranium.LOGGER.error("Could not save the choice for fullbright", e);
		}
	}
}
