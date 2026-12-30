package dev.uranium.client.menu.page;

/**
 * A screen of the game that shows a page of ours. The game asks for these screens by their class, for example to find out whether
 * a world is still loading, so a page cannot simply stand in for them.
 */
public interface Wrapped {
	Page page();
}
