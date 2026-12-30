package dev.uranium.client.menu.widget;

import dev.uranium.client.menu.text.Lines;
import dev.uranium.client.menu.text.TextWidth;

/** Shows how far a world or a connection has come. */
public final class LoadingView extends Widget {
	public interface Progress {
		/** The world or the server. */
		String name();

		/** From 0 to 1. */
		double fraction();

		/** What is being done right now. */
		String status();

		boolean isDone();
	}

	public static final int WIDTH = 160;
	private static final int WORLD_HEIGHT = 164;
	private static final int SERVER_HEIGHT = 96;

	private final Progress progress;
	private final boolean world;

	/** @param world a world lights up its chunks, a connection fills a chain of cells */
	public LoadingView(Progress progress, boolean world) {
		super("loading", progress.name());
		this.progress = progress;
		this.world = world;
	}

	public Progress progress() {
		return this.progress;
	}

	public boolean isWorld() {
		return this.world;
	}

	@Override
	public int rowHeight() {
		return this.world ? WORLD_HEIGHT : SERVER_HEIGHT;
	}

	@Override
	public boolean canFocus() {
		return false;
	}

	@Override
	protected String readValue() {
		return this.progress.status();
	}

	@Override
	protected void fit(TextWidth font) {
		this.setShown(Lines.clip(this.label(), this.width(), font), this.value(), font);
	}
}
