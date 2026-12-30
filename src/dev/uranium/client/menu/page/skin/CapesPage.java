package dev.uranium.client.menu.page.skin;

import dev.uranium.client.menu.data.Mojang;
import dev.uranium.client.menu.data.OfficialCape;
import dev.uranium.client.menu.data.Outfit.Piece;
import dev.uranium.client.menu.data.Outfit.Source;
import dev.uranium.client.menu.page.Make;
import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.Figure;
import dev.uranium.client.menu.widget.Fold;
import dev.uranium.client.menu.widget.Heading;
import dev.uranium.client.menu.widget.Picture;
import dev.uranium.client.menu.widget.WardrobeEntry;
import dev.uranium.client.menu.widget.Widget;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.jspecify.annotations.Nullable;

/** The cape of the account, ours, the official ones, and those the player has imported. Only the first one can be seen by others. */
final class CapesPage extends GarmentsPage {
	/** Whether the official ones are folded out. They are from the start if one of them is worn. */
	private boolean isOpen = Wardrobe.cape().source() == Source.OFFICIAL;
	private boolean hasComplained;

	CapesPage(Screen parent) {
		super("uranium.capes", Wardrobe.CAPES, parent);
	}

	@Override
	protected List<Widget> rows() {
		List<Widget> rows = new ArrayList<>();
		if (this.account.cape() != null) {
			rows.add(new Heading(this.name()));
			rows.add(this.cape(new Entry(Piece.ACCOUNT, this.account.cape()), Words.ours("uranium.capes.account"), Words.ours("uranium.capes.account.from")));
		}

		List<OfficialCape> owned = this.owned();
		if (!owned.isEmpty() && this.account.cape() == null) {
			rows.add(new Heading(this.name()));
		}

		for (OfficialCape cape : owned) {
			rows.add(this.official(cape, Words.ours("uranium.capes.owned")).withTip(Words.ours("uranium.capes.owned.tip")));
		}

		rows.add(new Heading(Words.ours("uranium.capes.built_in")));
		rows.add(this.entry(new Entry(Piece.NONE, null), Words.ours("uranium.capes.none"), Words.ours("uranium.capes.none.from")));
		rows.add(this.cape(new Entry(Piece.URANIUM, Wardrobe.uraniumCape()), Words.ours("uranium.capes.uranium"), Words.ours("uranium.capes.uranium.from")).withTip(Words.ours("uranium.capes.uranium.tip")));
		List<OfficialCape> others = OfficialCape.ALL.stream().filter(cape -> !owned.contains(cape)).toList();
		rows.add(new Fold("uranium.capes.official", Words.ours("uranium.capes.official"), Integer.toString(others.size()), () -> this.isOpen, this::turn).withTip(Words.ours("uranium.capes.official.tip")));
		if (this.isOpen) {
			Wardrobe.OFFICIAL.fetchAll(this::missing);
			for (OfficialCape cape : others) {
				rows.add(this.official(cape, cape.from()).withTip(Words.ours("uranium.capes.official.look")));
			}
		}

		this.addImported(rows);
		rows.add(Make.plus("uranium.capes.import", "uranium.capes.import", this::chooseFile).withTip(Words.ours("uranium.capes.import.tip")));
		return rows;
	}

	private WardrobeEntry official(OfficialCape cape, String description) {
		return this.cape(new Entry(Piece.official(cape.id()), null), cape.name(), description).withIcon(() -> icon(cape));
	}

	/** Those that the account may wear. */
	private List<OfficialCape> owned() {
		return Wardrobe.REAL.capes().stream().map(cape -> OfficialCape.of(cape.texture(), cape.name())).distinct().toList();
	}

	@Override
	public void added() {
		super.added();
		Wardrobe.REAL.ask();
	}

	/** As long as nobody knows which capes the account owns, an official one may be one of them. */
	@Override
	protected boolean isOnlyForYou() {
		Piece worn = Wardrobe.cape();
		return switch (worn.source()) {
			case URANIUM, IMPORTED -> true;
			case OFFICIAL -> Wardrobe.REAL.known() != null && Wardrobe.REAL.owned(OfficialCape.byId(worn.name())) == null;
			case ACCOUNT, NONE -> false;
		};
	}

	/** Mojang only lets an account wear a cape that it owns. */
	@Override
	protected @Nullable Use use() {
		Piece worn = Wardrobe.cape();
		if (worn.source() == Source.URANIUM || worn.source() == Source.IMPORTED) {
			return this.refuse("uranium.account.cape.own");
		}

		if (worn.source() == Source.ACCOUNT) {
			return this.refuse("uranium.account.cape.same");
		}

		Mojang.Account account = Wardrobe.REAL.known();
		if (account == null) {
			Throwable problem = Wardrobe.REAL.problem();
			Wardrobe.REAL.ask();
			return problem == null ? this.refuse("uranium.account.asking") : this.refuse(problem);
		}

		if (worn.source() == Source.NONE) {
			return account.cape().isEmpty() ? this.refuse("uranium.account.cape.same")
					: new Use(Words.ours("uranium.capes.none.from"), Words.ours("uranium.account.cape.none.sentence"), Wardrobe.REAL::wearNoCape);
		}

		OfficialCape cape = OfficialCape.byId(worn.name());
		Mojang.OwnedCape owned = Wardrobe.REAL.owned(cape);
		if (owned == null) {
			return this.refuse("uranium.account.cape.foreign");
		}

		return owned.isWorn() ? this.refuse("uranium.account.cape.same") : new Use(cape.name(), Words.ours("uranium.account.cape.sentence"), done -> Wardrobe.REAL.wearCape(owned, done));
	}

	private void turn() {
		this.isOpen = !this.isOpen;
		this.hasComplained = false;
		this.rebuild();
	}

	/** Without the internet they all stay away, and that is said once. */
	private void missing(Throwable problem) {
		if (!this.hasComplained && this.isOpen && Page.in(this.minecraft.gui.screen()) == this) {
			this.hasComplained = true;
			this.menu.refuse(problem instanceof Mojang.ProblemException asked && asked.problem() != Mojang.Problem.NOBODY ? trouble(asked.problem()) : Words.ours("uranium.mojang.broken"));
		}
	}

	private static @Nullable Picture icon(OfficialCape cape) {
		Garment garment = Wardrobe.OFFICIAL.get(cape.id());
		return garment == null ? null : garment.icon();
	}

	/** Putting on a cape also makes it visible, if the player had hidden all capes. */
	private WardrobeEntry cape(Entry entry, String name, String description) {
		return this.entry(entry, name, description).orWhile(() -> !this.options.isModelPartEnabled(PlayerModelPart.CAPE));
	}

	/** Who has no cape wears none. */
	@Override
	protected boolean isWorn(Piece piece) {
		Piece worn = Wardrobe.cape();
		return worn.equals(piece) || piece.source() == Source.NONE && worn.source() == Source.ACCOUNT && this.account.cape() == null;
	}

	@Override
	protected void wear(Piece piece) {
		Wardrobe.wearCape(piece);
		if (piece.source() != Source.NONE) {
			this.options.setModelPart(PlayerModelPart.CAPE, true);
		}
	}

	/** This page also shows a cape that is hidden everywhere else. */
	@Override
	protected void dress(Figure figure) {
		Entry focused = this.focused();
		Garment cape = focused == null ? this.cape() : focused.piece().source() == Source.OFFICIAL ? Wardrobe.OFFICIAL.get(focused.piece().name()) : focused.garment();
		this.dress(figure, this.skin(), this.isSlim(), cape);
	}

	@Override
	protected boolean showsBack() {
		return true;
	}

	@Override
	protected String wrongShape() {
		return Words.ours("uranium.capes.wrong");
	}

	@Override
	protected String removeQuestion() {
		return "uranium.capes.remove";
	}
}
