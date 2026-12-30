package dev.uranium.client.menu.layout;

import dev.uranium.client.menu.text.TextWidth;
import dev.uranium.client.menu.widget.MessageText;
import dev.uranium.client.menu.widget.Widget;
import java.util.ArrayList;
import java.util.List;

/**
 * Something to read in the middle, and below it what can be set before going on.
 *
 * @param rows usually none
 */
public record Message(MessageText text, List<Widget> rows) implements Arrangement {
	private static final int WIDEST = 360;
	private static final int MARGIN = 24;
	private static final int BEFORE_ROWS = 14;

	@Override
	public List<Widget> widgets() {
		List<Widget> all = new ArrayList<>(this.rows);
		all.addFirst(this.text);
		return all;
	}

	@Override
	public int arrange(Frame frame, TextWidth font) {
		int width = Math.min(WIDEST, frame.width() - 2 * MARGIN);
		int height = this.text.wrap(width, font);
		this.text.place(frame.centreX() - width / 2, 0, width, height);
		if (this.rows.isEmpty()) {
			return height;
		}

		Column column = new Column(frame.onlyColumn(), height + BEFORE_ROWS, frame.columnWidth());
		for (Widget row : this.rows) {
			column.add(row, Rows.ROW);
		}

		return column.y();
	}
}
