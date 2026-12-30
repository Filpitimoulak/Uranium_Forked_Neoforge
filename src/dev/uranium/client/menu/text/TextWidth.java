package dev.uranium.client.menu.text;

/** How wide a text is in GUI pixels, without the gap behind its last letter. */
@FunctionalInterface
public interface TextWidth {
	int of(String text);
}
