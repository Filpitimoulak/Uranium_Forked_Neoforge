package dev.uranium.client.menu.page.skin;

import dev.uranium.client.menu.data.OfficialCape;
import dev.uranium.client.menu.data.Outfit.Piece;
import dev.uranium.client.menu.page.Make;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.Link;
import dev.uranium.client.menu.widget.Toggle;
import dev.uranium.client.menu.widget.Widget;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.jspecify.annotations.Nullable;

/** What the player looks like: which parts of the skin are to be seen, and the ways to other skins and capes. */
public final class SkinPage extends TurntablePage {
	private static final String CHANGE_CAPE = "uranium.capes";
	private static final String CAPE = "uranium.skin.cape";

	public SkinPage(@Nullable Screen parent) {
		super("uranium.skin", "options.skinCustomisation.title", parent);
	}

	@Override
	protected List<Widget> rows() {
		return List.of(
				Make.withTip(new Link("uranium.skins", Words.ours("uranium.skins"), Wardrobe::skinName, () -> this.open(new SkinsPage(this))), "uranium.skins"),
				Make.withTip(new Link(CHANGE_CAPE, Words.ours("uranium.capes"), this::capeName, () -> this.open(new CapesPage(this))), CHANGE_CAPE),
				this.part("uranium.skin.cape", "options.modelPart.cape", PlayerModelPart.CAPE),
				this.part("uranium.skin.hat", "options.modelPart.hat", PlayerModelPart.HAT),
				this.part("uranium.skin.jacket", "options.modelPart.jacket", PlayerModelPart.JACKET),
				this.part("uranium.skin.left_sleeve", "options.modelPart.left_sleeve", PlayerModelPart.LEFT_SLEEVE),
				this.part("uranium.skin.right_sleeve", "options.modelPart.right_sleeve", PlayerModelPart.RIGHT_SLEEVE),
				this.part("uranium.skin.left_leg", "options.modelPart.left_pants_leg", PlayerModelPart.LEFT_PANTS_LEG),
				this.part("uranium.skin.right_leg", "options.modelPart.right_pants_leg", PlayerModelPart.RIGHT_PANTS_LEG),
				Make.cycle("uranium.skin.main_hand", "options.mainHand", () -> List.of(HumanoidArm.values()), this.options.mainHand()::get, this.options.mainHand()::set, arm -> arm.caption().getString()));
	}

	private Toggle part(String key, String gameKey, PlayerModelPart part) {
		return Make.toggle(key, gameKey, () -> this.options.isModelPartEnabled(part), on -> this.options.setModelPart(part, on));
	}

	private String capeName() {
		Piece cape = Wardrobe.cape();
		return switch (cape.source()) {
			case ACCOUNT -> Words.ours(this.account.cape() == null ? "uranium.capes.none" : "uranium.capes.account");
			case NONE -> Words.ours("uranium.capes.none");
			case URANIUM -> Words.ours("uranium.capes.uranium");
			case OFFICIAL -> OfficialCape.byId(cape.name()).name();
			case IMPORTED -> cape.name();
		};
	}

	@Override
	protected boolean showsBack() {
		Widget focused = this.menu.focused();
		return focused != null && (focused.id().equals(CAPE) || focused.id().equals(CHANGE_CAPE));
	}
}
