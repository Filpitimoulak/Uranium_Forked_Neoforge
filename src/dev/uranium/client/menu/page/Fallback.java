package dev.uranium.client.menu.page;

import dev.uranium.Uranium;
import net.minecraft.client.Minecraft;

/** If one of our pages fails, the game's own screens are used until it is started again. */
public final class Fallback {
	private static boolean active;

	private Fallback() {
	}

	public static boolean isActive() {
		return active;
	}

	/** @param what the page or screen that did not work */
	static void start(String what, Throwable problem) {
		if (!active) {
			active = true;
			Uranium.LOGGER.error("{} failed. Minecraft's own menus are used until the game is started again", what, problem);
		}
	}

	/** Goes from this page to the game's own one, as soon as nothing is in the middle of using it. */
	static void leave(Page page, Throwable problem) {
		start(page.getClass().getName(), problem);
		Minecraft minecraft = Minecraft.getInstance();
		minecraft.schedule(() -> {
			if (Page.in(minecraft.gui.screen()) == page) {
				minecraft.gui.setScreen(page.vanilla());
			}
		});
	}
}
