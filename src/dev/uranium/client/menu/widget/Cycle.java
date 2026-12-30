package dev.uranium.client.menu.widget;

/** A setting with a few choices, one after the other. */
public final class Cycle extends Widget {
	/** The setting behind it. */
	public interface Setting {
		String text();

		/** Whether it stands for "nothing", which is shown darker. */
		boolean isOff();

		/** @param direction 1 for the next choice, -1 for the one before. After the last one comes the first */
		void step(int direction);
	}

	private static final int ARROWS = 18;

	private final Setting setting;

	public Cycle(String id, String label, Setting setting) {
		super(id, label);
		this.setting = setting;
	}

	public boolean isOff() {
		return this.setting.isOff();
	}

	@Override
	protected String readValue() {
		return this.setting.text();
	}

	@Override
	protected int roomBesideValue() {
		return ARROWS;
	}

	@Override
	public void use(Host host) {
		this.step(host, 1);
	}

	@Override
	public void useBackwards(Host host) {
		this.step(host, -1);
	}

	@Override
	public boolean step(Host host, int direction) {
		if (this.refuses(host)) {
			return true;
		}

		this.setting.step(direction);
		host.changed(this, Sound.CYCLE);
		return true;
	}
}
