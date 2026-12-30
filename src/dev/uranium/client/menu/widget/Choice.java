package dev.uranium.client.menu.widget;

import java.util.function.BooleanSupplier;

/** One of several rows of which exactly one is chosen, like the languages. */
public final class Choice extends Widget {
	private static final int BOX_AND_GAP = 13;
	private static final int SPARKS = 9;

	private final BooleanSupplier chosen;
	private final Runnable choose;

	public Choice(String id, String label, BooleanSupplier chosen, Runnable choose) {
		super(id, label);
		this.chosen = chosen;
		this.choose = choose;
	}

	public boolean isChosen() {
		return this.chosen.getAsBoolean();
	}

	@Override
	protected int roomBesideValue() {
		return BOX_AND_GAP;
	}

	@Override
	public void use(Host host) {
		this.choose.run();
		host.changed(this, Sound.ON);
		host.burst(this.right() - 3, this.y() + 4, SPARKS);
	}
}
