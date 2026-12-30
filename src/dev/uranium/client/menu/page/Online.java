package dev.uranium.client.menu.page;

import com.mojang.authlib.minecraft.BanDetails;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;

/** Whether the player may play with others. */
public final class Online {
	private Online() {
	}

	/** The same reasons that the game gives. Empty if nothing stands in the way. */
	public static String whyNot() {
		Minecraft game = Minecraft.getInstance();
		if (game.allowsMultiplayer()) {
			return "";
		}

		if (game.isNameBanned()) {
			return I18n.get("title.multiplayer.disabled.banned.name");
		}

		BanDetails ban = game.multiplayerBan();
		return I18n.get(ban == null ? "title.multiplayer.disabled" : ban.expires() != null ? "title.multiplayer.disabled.banned.temporary" : "title.multiplayer.disabled.banned.permanent");
	}
}
