package dev.uranium.client.menu.layout;

import dev.uranium.client.menu.text.TextWidth;
import dev.uranium.client.menu.widget.Heading;
import dev.uranium.client.menu.widget.Widget;
import java.util.ArrayList;
import java.util.List;

/** Two lists with headings that are filled one after the other: keys, advancements and statistics. */
public record Columns(List<Widget> left, List<Widget> right, int pitch) implements Arrangement {
	public static final int KEYS = 15;
	public static final int STATISTICS = 18;
	public static final int ADVANCEMENTS = 22;
	public static final int SETTINGS = 22;
	private static final int BEFORE_HEADING = 6;
	/** Rows that stand closely have less room for the mouse. */
	private static final int CLOSE_REACH = 3;

	@Override
	public List<Widget> widgets() {
		List<Widget> all = new ArrayList<>(this.left);
		all.addAll(this.right);
		return all;
	}

	@Override
	public int arrange(Frame frame, TextWidth font) {
		int leftEnd = this.fill(new Column(frame.leftColumn(), 0, frame.columnWidth()), this.left, false);
		int rightStart = frame.hasTwoColumns() ? 0 : leftEnd;
		return Math.max(leftEnd, this.fill(new Column(frame.rightColumn(), rightStart, frame.columnWidth()), this.right, !frame.hasTwoColumns()));
	}

	private int fill(Column column, List<Widget> widgets, boolean goesOn) {
		for (int i = 0; i < widgets.size(); i++) {
			Widget widget = widgets.get(i);
			if (widget instanceof Heading && (i > 0 || goesOn)) {
				column.gap(BEFORE_HEADING);
			}

			widget.setReach(this.pitch == KEYS ? CLOSE_REACH : 4);
			column.add(widget, this.pitch);
		}

		return column.y();
	}
}
