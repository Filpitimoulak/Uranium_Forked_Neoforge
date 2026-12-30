package dev.uranium.client.menu.page.worlds;

import dev.uranium.client.menu.data.LastPlayed;
import dev.uranium.client.menu.data.WorldFiles;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.ListEntry;
import dev.uranium.client.menu.widget.Picture;
import java.time.ZonedDateTime;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.SharedConstants;
import net.minecraft.world.level.storage.LevelSummary;
import org.jspecify.annotations.Nullable;

/** A world in the list, in words. */
record World(LevelSummary summary, WorldFiles files, String lastPlayed) implements ListEntry.Subject {
	private static final long NEVER = -1;

	static World of(LevelSummary summary, WorldFiles files) {
		return new World(summary, files, lastPlayed(summary));
	}

	private static String lastPlayed(LevelSummary summary) {
		if (summary.getLastPlayed() == NEVER) {
			return "";
		}

		LastPlayed.Words words = Words.areOurs() ? new LastPlayed.Words(Words.ours("uranium.worlds.today"), Words.ours("uranium.worlds.yesterday")) : null;
		return LastPlayed.text(summary.getLastPlayed(), ZonedDateTime.now(), Words.locale(), words);
	}

	String id() {
		return this.summary.getLevelId();
	}

	@Override
	public String name() {
		return this.summary.getLevelName();
	}

	@Override
	public @Nullable Picture picture() {
		return this.files.small(this.id());
	}

	/** A world that cannot be read has no mode and nothing else that is worth showing. */
	boolean isReadable() {
		return !(this.summary instanceof LevelSummary.CorruptedLevelSummary || this.summary instanceof LevelSummary.SymlinkLevelSummary);
	}

	/** Whether something about it is more important than when it was played. */
	private boolean isSpecial() {
		return !this.isReadable() || this.summary.isDisabled();
	}

	@Override
	public String detail() {
		if (this.isSpecial()) {
			return this.summary.getInfo().getString();
		}

		return this.lastPlayed.isEmpty() ? this.mode() : this.mode() + ", " + this.lastPlayed;
	}

	String mode() {
		return this.summary.isHardcore() ? I18n.get("selectWorld.gameMode.hardcore") : this.summary.getGameMode().getShortDisplayName().getString();
	}

	String difficulty() {
		return this.summary.getSettings().difficultySettings().difficulty().getDisplayName().getString();
	}

	/** The version it was played with, if that is not the one that is running. */
	String otherVersion() {
		String version = this.summary.getWorldVersionName().getString();
		return version.equals(SharedConstants.getCurrentVersion().name()) ? "" : version;
	}

	/** What the game says when the mouse is over it, and its folder if that has another name. */
	String tip() {
		if (!this.isReadable()) {
			return this.summary.getInfo().getString();
		} else if (this.summary.isLocked()) {
			return I18n.get("selectWorld.locked");
		} else if (this.summary.requiresManualConversion()) {
			return I18n.get("selectWorld.conversion.tooltip");
		} else if (!this.summary.isCompatible()) {
			return I18n.get("selectWorld.incompatible.tooltip");
		} else if (this.summary.isDowngrade()) {
			return I18n.get("selectWorld.tooltip.fromNewerVersion1") + " " + I18n.get("selectWorld.tooltip.fromNewerVersion2");
		} else if (this.summary.requiresFileFixing()) {
			return I18n.get("selectWorld.requiresFileFixingTooltip.play");
		} else if (this.summary.shouldBackup()) {
			return I18n.get("selectWorld.tooltip.snapshot1") + " " + I18n.get("selectWorld.tooltip.snapshot2");
		} else if (this.summary.isExperimental()) {
			return I18n.get("selectWorld.experimental");
		}

		return this.name().equals(this.id()) ? "" : I18n.get("selectWorld.targetFolder", this.id());
	}
}
