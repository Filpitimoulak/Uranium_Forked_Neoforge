package dev.uranium.client.menu.widget;

import java.util.function.Supplier;

/** Goes to another screen or does something at once. */
public final class Link extends Widget {
	private static final int ARROW = 10;
	private static final int SPARKS = 14;

	private final Supplier<String> summary;
	private final Runnable action;

	public Link(String id, String label, Runnable action) {
		this(id, label, () -> "", action);
	}

	/** @param summary what is set behind the link, in a word or two */
	public Link(String id, String label, Supplier<String> summary, Runnable action) {
		super(id, label);
		this.summary = summary;
		this.action = action;
	}

	@Override
	protected String readValue() {
		return this.summary.get();
	}

	@Override
	protected int roomBesideValue() {
		return ARROW;
	}

	@Override
	public void use(Host host) {
		host.burst(this.x() + this.width() / 2.0, this.y() + 4, SPARKS);
		host.clearNotice();
		this.action.run();
	}
}
