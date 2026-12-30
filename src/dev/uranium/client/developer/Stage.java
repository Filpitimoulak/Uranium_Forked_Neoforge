package dev.uranium.client.developer;

import dev.uranium.client.distant.DistantLand;
import dev.uranium.client.distant.Range;
import dev.uranium.client.view.Zoom;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Remembers what the player has chosen while a show uses something else. Nothing of that is ever saved. */
final class Stage {
	private final int range = Range.blocks();
	private final boolean land = DistantLand.isOn();
	private final boolean hidden = Minecraft.getInstance().gui.hud.isHidden();

	int range() {
		return this.range;
	}

	boolean hasLand() {
		return this.land;
	}

	/** Clears the view. */
	void set() {
		if (!Minecraft.getInstance().gui.hud.isHidden()) {
			Minecraft.getInstance().gui.hud.toggle();
		}
	}

	void restore() {
		Zoom.hold(0);
		this.land(this.land, this.range);
		if (Minecraft.getInstance().gui.hud.isHidden() != this.hidden) {
			Minecraft.getInstance().gui.hud.toggle();
		}

		if (TestWorld.isOpen()) {
			Step.command(List.of("kill @e[type=!player]", "difficulty peaceful"));
		}
	}

	/** Next to a mod that draws the world itself there is none, and then the show goes on without. */
	void land(boolean on, int range) {
		if (DistantLand.isAvailable()) {
			Range.use(range);
			DistantLand.use(on);
		}
	}
}
