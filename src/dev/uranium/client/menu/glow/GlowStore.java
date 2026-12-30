package dev.uranium.client.menu.glow;

import dev.uranium.client.menu.text.MenuFont;
import dev.uranium.client.menu.text.Shape;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import org.jspecify.annotations.Nullable;

/**
 * Remembers every light that was baked, so that each one is baked only once. Baking happens on other threads. Until it is done
 * there is no light yet, which is a frame or two.
 */
public final class GlowStore {
	/** @param letters the large ones of the logo */
	public record Ready(Glow dot, Glow aura, Map<Shape, Glow> letters) {
	}

	private static final int MOST_TEXTS = 200;
	private static final int MOST_BOXES = 100;
	private static final int MOST_LETTERS = 64;
	private static final int TITLE_CELL = 2;
	private static final Glow NOT_YET = new Glow(0, 0, 0, new int[0]);

	private final MenuFont font;
	private final Executor baker;
	private final Ready ready;
	private final Object2ObjectLinkedOpenHashMap<String, Glow> texts = new Object2ObjectLinkedOpenHashMap<>();
	private final Object2ObjectLinkedOpenHashMap<Shape, Glow> letters = new Object2ObjectLinkedOpenHashMap<>();
	private final Int2ObjectLinkedOpenHashMap<Glow> boxes = new Int2ObjectLinkedOpenHashMap<>();
	private final Queue<Runnable> finished = new ConcurrentLinkedQueue<>();
	private int baking;

	/** @param baker where the baking is done */
	public GlowStore(MenuFont font, Ready ready, Executor baker) {
		this.font = font;
		this.ready = ready;
		this.baker = baker;
	}

	public Glow dot() {
		return this.ready.dot;
	}

	/** The light behind the player's figure and behind a world that is loading. */
	public Glow aura() {
		return this.ready.aura;
	}

	public @Nullable Glow text(String text) {
		Glow glow = this.texts.getAndMoveToLast(text);
		if (glow == null) {
			makeRoom(this.texts, MOST_TEXTS);
			this.texts.put(text, NOT_YET);
			this.bake(() -> this.font.canWrite(text) ? GlowBaker.bake(this.font.shape(text), 1, GlowBaker.TEXT) : NOT_YET, result -> this.texts.replace(text, result));
			glow = this.texts.get(text);
		}

		return glow == NOT_YET ? null : glow;
	}

	/** Of a letter of the logo or of a title. */
	public @Nullable Glow letter(Shape letter) {
		Glow glow = this.ready.letters.get(letter);
		if (glow == null) {
			glow = this.letters.getAndMoveToLast(letter);
		}

		if (glow == null) {
			makeRoom(this.letters, MOST_LETTERS);
			this.letters.put(letter, NOT_YET);
			this.bake(() -> GlowBaker.bake(letter, TITLE_CELL, GlowBaker.TITLE), result -> this.letters.replace(letter, result));
			glow = this.letters.get(letter);
		}

		return glow == NOT_YET ? null : glow;
	}

	public @Nullable Glow box(int width, int height) {
		int key = width << 16 | height;
		Glow glow = this.boxes.getAndMoveToLast(key);
		if (glow == null) {
			while (this.boxes.size() >= MOST_BOXES) {
				this.boxes.removeFirst();
			}

			this.boxes.put(key, NOT_YET);
			this.bake(() -> GlowBaker.bake(Shape.box(width, height), 1, GlowBaker.BOX), result -> this.boxes.replace(key, result));
			glow = this.boxes.get(key);
		}

		return glow == NOT_YET ? null : glow;
	}

	/** The one that was not needed for the longest time goes first. */
	private static void makeRoom(Object2ObjectLinkedOpenHashMap<?, Glow> map, int most) {
		while (map.size() >= most) {
			map.removeFirst();
		}
	}

	private interface Recipe {
		Glow bake();
	}

	private interface Shelf {
		void put(Glow glow);
	}

	private void bake(Recipe recipe, Shelf shelf) {
		this.baking++;
		this.baker.execute(() -> {
			Glow glow = NOT_YET;
			try {
				glow = recipe.bake();
			} finally {
				Glow result = glow;
				this.finished.add(() -> shelf.put(result));
			}
		});
		this.collect();
	}

	/** Takes in what the other threads have finished. Once per frame. */
	public void collect() {
		for (Runnable result; (result = this.finished.poll()) != null;) {
			result.run();
			this.baking--;
		}
	}

	/** Whether some lights are still missing. */
	public boolean isBaking() {
		return this.baking > 0;
	}
}
