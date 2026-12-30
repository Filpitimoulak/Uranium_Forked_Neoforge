package dev.uranium.module;

import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * One optimization that can be switched on and off by itself.
 *
 * @param id        also the package its mixins live in, for example {@code terrain.draw_lists}
 * @param name      shown in the menu
 * @param what      what it changes, in one sentence
 * @param parity    why the result is the same as vanilla
 * @param onlyWith  the mod whose work this speeds up, or null when it is the game's own
 * @param handledBy mods that already do this job, or next to which it is better left alone; the module stays off when one of them is
 *                  installed
 */
public record Module(String id, String name, String what, String parity, @Nullable String onlyWith, List<String> handledBy) {
	private static final Set<String> EXTRAS = Set.of("distant", "menus", "view");

	public Module {
		handledBy = List.copyOf(handledBy);
	}

	/** The first part of the id, for example {@code terrain}. */
	public String group() {
		return this.id.substring(0, this.id.indexOf('.'));
	}

	/** The new menus, distant land and zoom have a switch like everything else, but do not make the game faster. */
	public boolean isOptimization() {
		return !EXTRAS.contains(this.group());
	}
}
