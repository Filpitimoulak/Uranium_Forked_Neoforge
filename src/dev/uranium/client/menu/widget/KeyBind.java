package dev.uranium.client.menu.widget;

/** A key that can be changed. While it listens, the next key or mouse button is taken. */
public final class KeyBind extends Widget {
	/** The key behind it. */
	public interface Setting {
		String text();

		/** Whether something else uses the same key. */
		boolean hasConflict();
	}

	private static final String LISTENING = "> ? <";

	private final Setting setting;
	private final String wayOut;
	private boolean listening;

	/** @param wayOut shown at the bottom while it listens: how to get out of it */
	public KeyBind(String id, String label, Setting setting, String wayOut) {
		super(id, label);
		this.setting = setting;
		this.wayOut = wayOut;
	}

	@Override
	public String tip() {
		return this.listening ? this.wayOut : super.tip();
	}

	public Setting setting() {
		return this.setting;
	}

	public boolean isListening() {
		return this.listening;
	}

	public boolean hasConflict() {
		return this.setting.hasConflict();
	}

	public void setListening(boolean listening) {
		this.listening = listening;
	}

	@Override
	protected String readValue() {
		return this.listening ? LISTENING : this.setting.hasConflict() ? "! " + this.setting.text() + " !" : this.setting.text();
	}

	@Override
	public void use(Host host) {
		host.listen(this);
	}
}
