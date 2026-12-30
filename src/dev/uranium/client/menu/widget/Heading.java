package dev.uranium.client.menu.widget;

/** Starts a group of rows. */
public final class Heading extends Widget {
	public Heading(String label) {
		super("heading." + label, label);
	}

	@Override
	public boolean canFocus() {
		return false;
	}
}
