package dev.uranium.client.menu.page.options;

import dev.uranium.client.menu.widget.Widget;
import java.util.List;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputQuirks;
import org.jspecify.annotations.Nullable;

/** Mouse and movement. */
public final class ControlsPage extends SettingsPage {
	/** The game keeps ten to the power of a hundredth of these numbers, so equal steps feel equally large. */
	private static final Settings.Scale<Double> SCROLLING = new Settings.Scale<>(-200, 100, 10, times -> Math.log10(times) * 100, number -> Math.pow(10, (number + 0.5) / 100));

	public ControlsPage(@Nullable Screen parent) {
		super("uranium.controls", "controls.title", parent);
	}

	@Override
	protected Screen vanilla() {
		return new ControlsScreen(this.parent, this.options);
	}

	@Override
	protected void addRows(List<Widget> rows) {
		rows.add(this.settings.slider("uranium.controls.sensitivity", this.options.sensitivity(), Settings.Scale.from0To1(0, 200, 1), Settings::percent));
		rows.add(this.settings.slider("uranium.controls.scrolling", this.options.mouseWheelSensitivity(), SCROLLING, ControlsPage::times));
		rows.add(this.settings.cycle("uranium.controls.sneak", this.options.toggleCrouch()));
		rows.add(this.settings.cycle("uranium.controls.sprint", this.options.toggleSprint()));
		rows.add(this.settings.toggle("uranium.controls.auto_jump", this.options.autoJump()));
		rows.add(this.settings.slider("uranium.controls.sprint_window", this.options.sprintWindow(), Settings.Scale.whole(this.options.sprintWindow())));
		rows.add(this.settings.cycle("uranium.controls.attack", this.options.toggleAttack()));
		rows.add(this.settings.cycle("uranium.controls.use", this.options.toggleUse()));
		rows.add(this.settings.toggle("uranium.controls.invert_y", this.options.invertMouseY()));
		rows.add(this.settings.toggle("uranium.controls.invert_x", this.options.invertMouseX()));
		rows.add(this.settings.toggle("uranium.controls.discrete", this.options.discreteMouseScroll()));
		rows.add(this.settings.toggle("uranium.controls.cursor", this.options.allowCursorChanges()));
		rows.add(this.settings.toggle("uranium.controls.operator_items", this.options.operatorItemsTab()));
		rows.add(this.settings.toggle("uranium.controls.quit_shortcuts", this.options.quitShortcuts()));
		if (InputQuirks.EMULATE_RIGHT_CLICK_WITH_CTRL_KEY) {
			rows.add(this.settings.toggle("uranium.controls.ctrl_click", this.options.ctrlClickEmulatesRightClick()));
		}
	}

	/** For example 1x or 1.26x. */
	private static String times(double number) {
		double times = Math.round(Math.pow(10, Math.round(number) / 100.0) * 100) / 100.0;
		return (times == Math.rint(times) ? String.valueOf((long) times) : String.valueOf(times)) + "x";
	}
}
