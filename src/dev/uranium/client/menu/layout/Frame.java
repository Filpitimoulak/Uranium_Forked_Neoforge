package dev.uranium.client.menu.layout;

/** The parts of a screen that are the same on every page. All numbers are the game's GUI pixels. */
public record Frame(int width, int height) {
	private static final int TITLE_AND_GAP = 36;
	private static final int BELOW_VIEW = 52;
	private static final int TWO_COLUMNS_FROM = 420;
	public static final int COLUMN_GAP = 30;
	public static final int FOOTER_GAP = 60;

	public int centreX() {
		return this.width >> 1;
	}

	public int centreY() {
		return this.height >> 1;
	}

	/** Top of the title. */
	public int top() {
		return (int) Math.round(Math.clamp(this.height * 0.085, 18, 60));
	}

	/** Start of the part that scrolls. */
	public int viewTop() {
		return this.top() + TITLE_AND_GAP;
	}

	public int viewBottom() {
		return this.height - BELOW_VIEW;
	}

	public int viewHeight() {
		return this.viewBottom() - this.viewTop();
	}

	public int footerY() {
		return this.height - 24;
	}

	public int tipY() {
		return this.height - 42;
	}

	public int logoY() {
		return this.centreY() - 90;
	}

	public boolean hasTwoColumns() {
		return this.width >= TWO_COLUMNS_FROM;
	}

	public int columnWidth() {
		return this.hasTwoColumns() ? Math.min(190, (this.width - 76) >> 1) : Math.min(230, this.width - 44);
	}

	/** Left column, or the only one. */
	public int leftColumn() {
		return this.hasTwoColumns() ? this.centreX() - this.columnWidth() - COLUMN_GAP / 2 : this.onlyColumn();
	}

	/** Right column. The same as the left one if there is no room for two. */
	public int rightColumn() {
		return this.hasTwoColumns() ? this.centreX() + COLUMN_GAP / 2 : this.onlyColumn();
	}

	/** Where a page with just one column starts. */
	public int onlyColumn() {
		return (int) Math.floor(this.centreX() - this.columnWidth() / 2.0);
	}
}
