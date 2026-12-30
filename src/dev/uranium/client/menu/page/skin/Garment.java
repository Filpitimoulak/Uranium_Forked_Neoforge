package dev.uranium.client.menu.page.skin;

import com.google.common.hash.Hashing;
import com.mojang.blaze3d.platform.NativeImage;
import dev.uranium.client.menu.data.PictureFile;
import dev.uranium.client.menu.widget.Picture;
import dev.uranium.client.menu.widget.SkinPictures;
import dev.uranium.Uranium;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** A skin or a cape, ready to be drawn on the turntable and in the world. */
final class Garment {
	private static final String SLIM = "slim ";
	private static final String CLASSIC = "classic ";

	private final Picture picture;
	private final Picture icon;
	private final boolean slim;
	private final boolean wings;
	private final String id;
	/** The player it was copied from, or nothing. */
	private final String player;
	private final byte[] png;
	private ClientAsset.@Nullable Texture texture;

	private Garment(Picture picture, Picture icon, boolean slim, boolean wings, String id, String player, byte[] png) {
		this.picture = picture;
		this.icon = icon;
		this.slim = slim;
		this.wings = wings;
		this.id = id;
		this.player = player;
		this.png = png;
	}

	/** The game's own code brings old skins into today's shape, so they look the same as if the account had them. */
	static Garment skin(byte[] png) throws IOException {
		String note = PictureFile.note(png);
		boolean slim = note.startsWith(SLIM) || !note.startsWith(CLASSIC) && SkinPictures.isSlim(PictureFile.read(png)); // The game paints over the pixels that say so.
		NativeImage image = SkinTextureDownloader.processLegacySkin(NativeImage.read(png), "a file");
		try (image) {
			Picture picture = new Picture(image.getWidth(), image.getHeight(), image.getPixels());
			return new Garment(picture, SkinPictures.face(picture), slim, false, "wardrobe/skin/" + hash(png), note.substring(note.indexOf(' ') + 1), png);
		}
	}

	/** The arms are not always what the picture looks like, so they are written into it, and so is whose skin it was. */
	static byte[] copied(byte[] png, String player, boolean slim) throws IOException {
		return PictureFile.withNote(png, (slim ? SLIM : CLASSIC) + player);
	}

	static Garment cape(byte[] png) throws IOException {
		Picture picture = PictureFile.read(png);
		return new Garment(picture, SkinPictures.capeFront(picture), false, SkinPictures.hasWings(picture), "wardrobe/cape/" + hash(png), "", png);
	}

	private static String hash(byte[] png) {
		return Hashing.sha256().hashBytes(png).toString();
	}

	Picture picture() {
		return this.picture;
	}

	/** 16 by 16. */
	Picture icon() {
		return this.icon;
	}

	/** Whether the arms of this skin are 3 pixels wide. */
	boolean isSlim() {
		return this.slim;
	}

	/** Who it was copied from. Empty if it came from a file. */
	String player() {
		return this.player;
	}

	/** The whole file. */
	byte[] png() {
		return this.png;
	}

	/** Whether this cape says what an elytra looks like. */
	boolean hasWings() {
		return this.wings;
	}

	/** For the world. The graphics card gets it when it is needed for the first time, and like the game's own skins it stays there. */
	ClientAsset.Texture texture() {
		if (this.texture == null) {
			Identifier place = Identifier.fromNamespaceAndPath(Uranium.ID, this.id);
			try (NativeImage image = new NativeImage(this.picture.width(), this.picture.height(), false)) {
				int[] pixels = this.picture.argb();
				for (int i = 0; i < pixels.length; i++) {
					image.setPixel(i % this.picture.width(), i / this.picture.width(), pixels[i]);
				}

				Minecraft.getInstance().getTextureManager().registerProvider(place, new ExternalTextureProvider(TextureResources.from2dImage(place::toString, image)));
			}

			this.texture = new ClientAsset.ResourceTexture(place, place);
		}

		return this.texture;
	}
}
