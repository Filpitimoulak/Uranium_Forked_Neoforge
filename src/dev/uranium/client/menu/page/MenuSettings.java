package dev.uranium.client.menu.page;

import dev.uranium.Uranium;
import dev.uranium.mixin.UraniumMixinPlugin;
import dev.uranium.module.Choices;
import java.io.IOException;

/** Settings of the menus themselves. They are kept in {@code uranium.properties}. */
public final class MenuSettings {
	private static final String ANIMATION = "menus.animation";
	private static final Choices CHOICES = UraniumMixinPlugin.states().choices();
	private static boolean animation = CHOICES.get(ANIMATION, true);

	private MenuSettings() {
	}

	/** Whether anything in the menus moves. Otherwise everything shows its resting state at once. */
	public static boolean hasAnimation() {
		return animation;
	}

	public static void setAnimation(boolean on) {
		animation = on;
		try {
			CHOICES.set(ANIMATION, on, true);
		} catch (IOException e) {
			Uranium.LOGGER.warn("Could not save the setting for the menu animation", e);
		}
	}
}
