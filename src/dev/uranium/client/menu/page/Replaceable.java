package dev.uranium.client.menu.page;

import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;

/**
 * Every screen, as {@link Swap} sees it. The same screen may be opened again, for example as the way back. Then its page is the
 * same too and still has its focus.
 */
public interface Replaceable {
	@Nullable Screen uranium$page();

	void uranium$setPage(Screen page);

	/** Whether the player has asked for the game's own screen. */
	boolean uranium$isWanted();

	void uranium$want();
}
