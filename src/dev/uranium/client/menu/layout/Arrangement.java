package dev.uranium.client.menu.layout;

import dev.uranium.client.menu.text.TextWidth;
import dev.uranium.client.menu.widget.Widget;
import java.util.List;

/** What a page shows and in which order it is put on the screen. */
public interface Arrangement {
	/** In reading order. */
	List<Widget> widgets();

	/** Puts every widget in its place, starting at the height 0. Returns how much height they need. */
	int arrange(Frame frame, TextWidth font);
}
