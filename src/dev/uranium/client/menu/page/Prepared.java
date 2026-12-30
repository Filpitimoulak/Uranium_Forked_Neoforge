package dev.uranium.client.menu.page;

import dev.uranium.client.menu.draw.MenuFiles;
import dev.uranium.client.menu.glow.GlowStore;
import dev.uranium.client.menu.layout.Centred;
import dev.uranium.client.menu.layout.Frame;
import dev.uranium.client.menu.paint.PagePainter;
import dev.uranium.client.menu.state.Menu;
import dev.uranium.client.menu.state.Session;
import dev.uranium.client.menu.text.Lettering;
import dev.uranium.client.menu.text.MenuFont;
import dev.uranium.client.menu.widget.MenuItem;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** What another thread gets ready while the game is still loading, so that the main menu opens at once. */
public record Prepared(MenuFont letters, Lettering logo, PagePainter painter, GlowStore glows) {
	private static @Nullable CompletableFuture<Prepared> running;

	/** Can be called more than once. */
	public static void start() {
		if (running == null) {
			running = CompletableFuture.supplyAsync(Prepared::make, Util.backgroundExecutor());
		}
	}

	static Prepared get() {
		start();
		return running.join();
	}

	private static Prepared make() {
		MenuFont letters = MenuFiles.font();
		Lettering logo = MenuFiles.logo();
		PagePainter painter = new PagePainter(letters, logo);
		// Reading files is quick. Loading classes is not, so this uses a menu that nobody will see.
		Menu rehearsal = new Menu(new Session(sound -> {
		}, () -> true), letters);
		rehearsal.resize(new Frame(640, 360));
		rehearsal.show(new Centred(List.of(new MenuItem("", "", () -> {
		})), true), List.of());
		rehearsal.open();
		rehearsal.advance(0);
		return new Prepared(letters, logo, painter, new GlowStore(letters, MenuFiles.glows(logo), Util.backgroundExecutor()));
	}
}
