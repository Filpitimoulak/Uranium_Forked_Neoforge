# Uranium for NeoForge

> [!NOTE]
> This is an unofficial NeoForge version of [zogey/Uranium](https://github.com/zogey/Uranium), which is written for Fabric. All credit goes to its team. It is not made or checked by them. Please don't report problems with this version to them, and don't ask for it on their Discord.
>
> The port was made with an AI agent (Claude Code), directed and tested by the owner of this repository.

| Minecraft | Loader | Uranium |
|---|---|---|
| 26.4.1 | NeoForge 26.4.1.3-beta or newer, Java 25 | 0.1.2+test17h |

One mod for performance on Minecraft 26.4.1, with distant land, menus of its own and a zoom. What it does is the original's, see their README.

This version is NeoForge only. There is no Fabric code in it and no layer that translates between the two loaders: every place where the mod meets the game was checked against NeoForge's own version of the game. [CHANGES.md](CHANGES.md) explains what is different from the original and why it was done this way.

**Distant Land is off when you start for the first time.** Turn it on in Options, Video Settings, LOD Settings, Distant Land.

**It is still in testing**, like the original. Back up your world first.

## What it works with

Sodium and Lithium can stay: Uranium turns off its own parts that would do the same thing twice. Other mods are asked wherever NeoForge lets them decide, the same as without Uranium.

Not in this version, because they only exist on Fabric: the Mod Menu entry, support for blocks drawn through Fabric's renderer, and the checks for armor layers added through Fabric API.

## Install

Put the jar into `mods` and take an older Uranium jar out first.

## Build

`gradle build` with JDK 25. The jar is `build/libs/uranium-neoforge-26.4.1-<version>.jar`. [BUILDING.md](BUILDING.md) has the details.

## Updating to a new Uranium

A new version of the original is merged into this source and checked again, the same way every time. Two scripts in `tools/neoforge/` do the checking: one looks for anything left of Fabric, the other compares every mixin with NeoForge's changes to the game.

## The other pages

[CONTRIBUTING.md](CONTRIBUTING.md), [AGENTS.md](AGENTS.md), [SECURITY.md](SECURITY.md), the issue forms and the files in `.github/` are the original's, kept so that updates merge cleanly. They describe how the original team works. Their labels, commands and bots do not exist in this repository.

## License

LGPL-3.0-only, see [LICENSE](LICENSE), like Uranium. What comes from other people is listed in [NOTICE.md](NOTICE.md).

Uranium is not an official Minecraft product and Mojang and Microsoft have nothing to do with it.
