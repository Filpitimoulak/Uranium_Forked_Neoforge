package dev.uranium.client.menu;

import dev.uranium.Uranium;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import dev.uranium.loader.Loader;
import java.nio.file.Files;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;

/**
 * Our own letters, sounds, words and the shader, placed directly above the game's files. The game does not look into mods by
 * itself, only Fabric API makes it do so. Every resource pack the player picks still wins over them, and the list of packs in the
 * options stays as it was.
 */
public final class MenuPack {
	private static final PackLocationInfo OWN = new PackLocationInfo(Uranium.ID, Component.literal("Uranium"), PackSource.BUILT_IN, Optional.empty());
	/** Whoever has this one has all of our files. */
	private static final Identifier SHADER = Identifier.fromNamespaceAndPath(Uranium.ID, "shaders/core/menu.fsh");

	private MenuPack() {
	}

	/** @param packs the packs the game is about to load, lowest first */
	public static List<PackResources> addTo(List<PackResources> packs) {
		if (packs.stream().anyMatch(pack -> pack.getResource(PackType.CLIENT_RESOURCES, SHADER) != null)) {
			return packs;
		}

		// A folder of the same name may be in several places while the mod is being developed, but only one of them has the font.
		Optional<Path> font = Loader.mod(Uranium.ID).flatMap(mod -> mod.roots().stream().map(root -> root.resolve("assets/" + Uranium.ID + "/font")).filter(Files::exists).findFirst());
		if (font.isEmpty()) {
			Uranium.LOGGER.warn("The files of the menus are missing from the mod file");
			return packs;
		}

		int place = 0;
		for (int i = 0; i < packs.size(); i++) {
			if (packs.get(i).packId().equals("vanilla")) {
				place = i + 1;
			}
		}

		List<PackResources> result = new ArrayList<>(packs);
		result.add(place, new PathPackResources(OWN, font.get().getParent().getParent().getParent()));
		return List.copyOf(result);
	}
}
