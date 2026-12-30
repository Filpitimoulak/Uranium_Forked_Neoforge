package dev.uranium.client.menu.page;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * The buttons of one of the game's screens, used without showing that screen. So exactly the same happens as there, also if
 * another mod has changed it.
 */
public final class Buttons {
	private static final KeyEvent ENTER = new KeyEvent(InputConstants.KEY_RETURN, InputConstants.KEY_RETURN, 0, false);

	private Buttons() {
	}

	/** Makes the screen put its buttons on itself, if it has not done that yet. */
	public static List<AbstractButton> of(Screen screen) {
		if (screen.children().isEmpty()) {
			Minecraft game = Minecraft.getInstance();
			screen.init(game.getWindow().getGuiScaledWidth(), game.getWindow().getGuiScaledHeight());
		}

		List<AbstractButton> buttons = new ArrayList<>();
		for (GuiEventListener child : screen.children()) {
			if (child instanceof AbstractButton button) {
				buttons.add(button);
			}
		}

		return buttons;
	}

	public static void press(AbstractButton button) {
		button.onPress(ENTER);
	}

	/** @param key the key of the text on it. Returns whether there is such a button */
	public static boolean press(Screen screen, String key) {
		for (AbstractButton button : of(screen)) {
			if (button.getMessage().getContents() instanceof TranslatableContents text && text.getKey().equals(key)) {
				press(button);
				return true;
			}
		}

		return false;
	}
}
