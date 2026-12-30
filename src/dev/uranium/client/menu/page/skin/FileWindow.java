package dev.uranium.client.menu.page.skin;

import dev.uranium.Uranium;
import java.nio.ByteBuffer;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.system.MemoryUtil;

/** The system's window for choosing a file. The game goes on meanwhile. */
final class FileWindow {
	/** Only one at a time. */
	private static @Nullable FileWindow open;

	private final Consumer<Path> chosen;
	private final SDL_DialogFileFilter.Buffer filters = SDL_DialogFileFilter.calloc(1);
	private final ByteBuffer name = MemoryUtil.memUTF8("PNG");
	private final ByteBuffer pattern = MemoryUtil.memUTF8("png");
	private final SDL_DialogFileCallback callback = SDL_DialogFileCallback.create((data, files, filter) -> this.answer(files));

	private FileWindow(Consumer<Path> chosen) {
		this.chosen = chosen;
		this.filters.get(0).name(this.name).pattern(this.pattern);
	}

	/** @param chosen gets the picture on the game's own thread. Not called if the player has changed their mind */
	static void choosePicture(Consumer<Path> chosen) {
		if (open == null) {
			open = new FileWindow(chosen);
			SDLDialog.SDL_ShowOpenFileDialog(open.callback, MemoryUtil.NULL, Minecraft.getInstance().getWindow().handle(), open.filters, (CharSequence) null, false);
		}
	}

	/** Called from a thread of the system. @param files a list of names that ends with null, and nothing at all if it did not work */
	private void answer(long files) {
		String file = null;
		if (files == MemoryUtil.NULL) {
			Uranium.LOGGER.warn("Could not ask for a file: {}", SDLError.SDL_GetError());
		} else {
			long first = MemoryUtil.memGetAddress(files);
			file = first == MemoryUtil.NULL ? null : MemoryUtil.memUTF8(first);
		}

		String answer = file;
		Minecraft.getInstance().execute(() -> this.finish(answer));
	}

	private void finish(@Nullable String file) {
		open = null;
		this.callback.free();
		this.filters.free();
		MemoryUtil.memFree(this.name);
		MemoryUtil.memFree(this.pattern);
		if (file != null) {
			try {
				this.chosen.accept(Path.of(file));
			} catch (InvalidPathException e) {
				Uranium.LOGGER.warn("Not the name of a file: {}", file, e);
			}
		}
	}
}
