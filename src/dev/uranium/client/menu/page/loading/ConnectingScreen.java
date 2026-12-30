package dev.uranium.client.menu.page.loading;

import dev.uranium.client.menu.data.ServerStep;
import dev.uranium.client.menu.page.Buttons;
import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.Wrapped;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** Our page while the game looks for a server and logs in. The game's own screen does the work behind it. */
public final class ConnectingScreen extends ConnectScreen implements Wrapped, LoadingPage.Source {
	private static final long NARRATION_MS = 2000;

	private final ConnectScreen original;
	private final LoadingPage page;
	private ServerStep last = ServerStep.FINDING;
	private long lastNarration;

	public ConnectingScreen(ConnectScreen original) {
		super(original.parent, original.connectFailedTitle);
		this.original = original;
		this.page = new LoadingPage(this, false, false, () -> Buttons.press(original, "gui.cancel"), () -> original);
	}

	@Override
	public Page page() {
		return this.page;
	}

	@Override
	public String name() {
		return Destination.name();
	}

	/** Null if a mod says something of its own. */
	private @Nullable ServerStep step() {
		String key = this.original.status.getContents() instanceof TranslatableContents text ? text.getKey() : "";
		ServerStep step = ServerStep.of(key, this.original.connection != null);
		if (step != null) {
			this.last = step;
		}

		return step;
	}

	@Override
	public double fraction() {
		this.step();
		return this.last.fraction();
	}

	@Override
	public String status() {
		ServerStep step = this.step();
		return step == null ? this.original.status.getString() : LoadingPage.wordsFor(step);
	}

	@Override
	public void tick() {
		this.original.tick();
	}

	// The page does the rest

	@Override
	public void added() {
		this.page.added();
	}

	@Override
	public void removed() {
		this.page.removed();
	}

	@Override
	protected void init() {
		this.page.init(this.width, this.height);
	}

	@Override
	protected void repositionElements() {
		this.page.resize(this.width, this.height);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		this.page.extractBackground(graphics);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		this.page.extractRenderState(graphics);
		if (Util.getMillis() - this.lastNarration > NARRATION_MS) {
			this.lastNarration = Util.getMillis();
			this.minecraft.getNarrator().saySystemNow(Component.translatable("narrator.joining"));
		}
	}

	@Override
	protected void updateNarratedWidget(NarrationElementOutput output) {
		this.page.updateNarratedWidget(output);
	}

	@Override
	public Component getNarrationMessage() {
		return this.page.getNarrationMessage();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return this.page.keyPressed(event);
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		return this.page.keyReleased(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		return this.page.charTyped(event);
	}

	@Override
	public void mouseMoved(double x, double y) {
		this.page.mouseMoved(x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return this.page.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return this.page.mouseReleased(event);
	}
}
