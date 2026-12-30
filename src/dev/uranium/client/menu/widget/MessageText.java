package dev.uranium.client.menu.widget;

import dev.uranium.client.menu.text.Lines;
import dev.uranium.client.menu.text.TextWidth;
import java.util.List;

/** Something the player has to read: a headline and as many lines as the text needs. Nothing of it is ever cut off. */
public final class MessageText extends Widget {
	public static final int LINE = 12;
	private static final int AFTER_HEADLINE = 6;

	private final String text;
	private List<String> headline = List.of();
	private List<String> lines = List.of();

	/** @param headline may be empty, for example because it is the title of the page already */
	public MessageText(String headline, String text) {
		super("message", headline);
		this.text = text;
	}

	/** Breaks the text into lines for this width and says how tall they are together. */
	public int wrap(int width, TextWidth font) {
		this.headline = Lines.paragraphs(this.label(), width, font);
		this.lines = Lines.paragraphs(this.text, width, font);
		return this.textY() + this.lines.size() * LINE;
	}

	public List<String> headline() {
		return this.headline;
	}

	public List<String> lines() {
		return this.lines;
	}

	/** Where the text starts below the headline. */
	public int textY() {
		return this.headline.isEmpty() ? 0 : this.headline.size() * LINE + AFTER_HEADLINE;
	}

	@Override
	protected String readValue() {
		return this.text;
	}

	/** The lines are made by the page, which knows how much room there is. */
	@Override
	protected void fit(TextWidth font) {
	}

	@Override
	public boolean canFocus() {
		return false;
	}
}
