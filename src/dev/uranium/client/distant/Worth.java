package dev.uranium.client.distant;

/**
 * Decides whether enough land is known to show it on a server without a seed. While you run, the known share goes up and
 * down all the time. If the land came and went with it, the fog would jump to and fro and the horizon would flash.
 */
final class Worth {
	static final float ENOUGH = 0.5F;
	static final float LITTLE = 0.35F;
	/** So little that waiting would only show the edge of the last chunks. */
	static final float NOTHING = 0.1F;
	static final int MILLIS_TO_SHOW = 1000;
	static final int MILLIS_TO_HIDE = 5000;
	/** After it went away it stays away for a while. */
	static final int MILLIS_AWAY = 20_000;
	private boolean worth;
	private boolean started;
	private boolean hidden;
	/** Since when the share says the opposite of what is shown, or -1. */
	private long since = -1;
	private long hiddenAt;

	boolean update(float known, long now) {
		if (!this.started) {
			// Nothing was shown yet that could jump.
			this.started = true;
			this.worth = known >= ENOUGH;
			return this.worth;
		}

		boolean other = this.worth ? known < LITTLE : known >= ENOUGH;
		if (!other) {
			this.since = -1;
			return this.worth;
		}

		if (this.since < 0) {
			this.since = now;
		}

		if (this.worth) {
			if (known < NOTHING || now - this.since >= MILLIS_TO_HIDE) {
				this.worth = false;
				this.hidden = true;
				this.hiddenAt = now;
				this.since = -1;
			}
		} else if (now - this.since >= MILLIS_TO_SHOW && (!this.hidden || now - this.hiddenAt >= MILLIS_AWAY)) {
			this.worth = true;
			this.since = -1;
		}

		return this.worth;
	}
}
