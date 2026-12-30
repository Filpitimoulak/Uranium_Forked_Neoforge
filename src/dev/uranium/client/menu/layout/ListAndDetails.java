package dev.uranium.client.menu.layout;

import dev.uranium.client.menu.text.TextWidth;
import dev.uranium.client.menu.widget.Fact;
import dev.uranium.client.menu.widget.Heading;
import dev.uranium.client.menu.widget.ListEntry;
import dev.uranium.client.menu.widget.Widget;
import dev.uranium.client.menu.widget.WorldPicture;
import java.util.ArrayList;
import java.util.List;

/**
 * The worlds or the servers on the left, and what is known about the chosen one on the right.
 *
 * @param list    the entries, or one sentence if there are none
 * @param below   what can be added to the list
 * @param details a picture or a heading, facts, then what can be done
 */
public record ListAndDetails(List<Widget> list, List<Widget> below, List<Widget> details) implements Arrangement {
	private static final int ENTRY_PITCH = 27;
	private static final int EMPTY_PITCH = 20;
	private static final int AFTER_LIST = 4;
	private static final int FACT_PITCH = 14;
	private static final int BEFORE_ACTIONS = 6;
	private static final int BETWEEN_PARTS = 8;

	@Override
	public List<Widget> widgets() {
		List<Widget> all = new ArrayList<>(this.list);
		all.addAll(this.below);
		all.addAll(this.details);
		return all;
	}

	@Override
	public int arrange(Frame frame, TextWidth font) {
		Column left = new Column(frame.leftColumn(), 0, frame.columnWidth());
		for (Widget entry : this.list) {
			left.add(entry, entry instanceof ListEntry ? ENTRY_PITCH : EMPTY_PITCH);
		}

		left.gap(AFTER_LIST);
		for (Widget row : this.below) {
			left.add(row, Rows.ROW);
		}

		if (this.details.isEmpty()) {
			return left.y();
		}

		Column right = new Column(frame.rightColumn(), frame.hasTwoColumns() ? 0 : left.y() + BETWEEN_PARTS, frame.columnWidth());
		boolean facts = true;
		for (Widget row : this.details) {
			switch (row) {
				case WorldPicture picture -> right.add(picture, WorldPicture.HEIGHT + 8);
				case Heading heading -> right.add(heading, 1, Rows.ROW);
				case Fact fact -> right.add(fact, FACT_PITCH);
				default -> {
					if (facts) {
						right.gap(BEFORE_ACTIONS);
						facts = false;
					}

					right.add(row, Rows.ROW);
				}
			}
		}

		return Math.max(left.y(), right.y());
	}
}
