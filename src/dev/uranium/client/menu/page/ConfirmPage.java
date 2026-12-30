package dev.uranium.client.menu.page;

import dev.uranium.client.menu.layout.Arrangement;
import dev.uranium.client.menu.layout.Middle;
import dev.uranium.client.menu.widget.ConfirmText;
import dev.uranium.client.menu.widget.MenuItem;
import dev.uranium.client.menu.widget.Sound;
import java.util.List;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Asks before something that cannot be taken back. The focus starts on the way out. */
public final class ConfirmPage extends Page {
	private static final String CANCEL = "cancel";

	private final Question question;
	private final Runnable action;

	/**
	 * @param title the key of the title in our own words
	 * @param gameTitle the game's key for the same thing
	 * @param name what it is about
	 * @param sentence what will happen
	 * @param yes the word for doing it
	 */
	public record Question(String title, String gameTitle, String name, String sentence, String yes) {
	}

	/** @param action also opens the next screen */
	public ConfirmPage(Question question, Screen parent, Runnable action) {
		super(question.title, question.gameTitle, parent);
		this.question = question;
		this.action = action;
	}

	@Override
	protected Arrangement content() {
		return new Middle(new ConfirmText(this.question.name, this.question.sentence));
	}

	@Override
	protected List<MenuItem> footer() {
		return List.of(new MenuItem("yes", this.question.yes, () -> {
			this.menu.play(Sound.PRESS);
			this.action.run();
		}), new MenuItem(CANCEL, CommonComponents.GUI_CANCEL.getString(), this::goBack));
	}

	@Override
	public void added() {
		super.added();
		this.menu.focusQuietly(CANCEL);
	}

	@Override
	public Component getNarrationMessage() {
		return CommonComponents.joinForNarration(this.getTitle(), Component.literal(this.question.name), Component.literal(this.question.sentence));
	}

	@Override
	protected Screen vanilla() {
		return new ConfirmScreen(yes -> {
			if (yes) {
				this.action.run();
			} else {
				this.onClose();
			}
		}, Component.literal(this.question.name), Component.literal(this.question.sentence), Component.literal(this.question.yes), CommonComponents.GUI_CANCEL);
	}
}
