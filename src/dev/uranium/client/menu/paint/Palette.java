package dev.uranium.client.menu.paint;

/** Every colour of the menus. */
public final class Palette {
	/** The instant something is chosen, changed or lit. */
	public static final int HOT = 0xFFFFFF;
	/** Focused text and resting dots. */
	public static final int SELECTED = 0xC6FFB4;
	/** Values, lit cells, titles and headings. */
	public static final int ON = 0x62FF3D;
	/** Ordinary labels. */
	public static final int IDLE = 0x69BD54;
	/** Second lines, OFF, tips and frames. */
	public static final int DIM = 0x4B8A3C;
	/** Unlit cells and the line of a heading. */
	public static final int CELL = 0x1D4A14;
	/** Behind icons, and chunks that are not there yet. */
	public static final int DEEP = 0x0D240A;
	public static final int BLACK = 0x000000;

	public static final int SPARK = 0x7DFF5C;
	/** A letter of a title or of the logo before the reaction reaches it. */
	public static final int UNLIT_LETTER = 0x1D5C12;
	/** A letter that was just hit, and a chunk that has just come in. */
	public static final int WHITE_HOT = 0xF0FFE8;
	/** Empty cells of a field that is typed into, the front of the turntable and the darker chunks. */
	public static final int EMBER = 0x2F8A1F;
	public static final int CHUNK = 0x3FC425;
	public static final int NAME_TAG = 0x16200F;

	private Palette() {
	}
}
