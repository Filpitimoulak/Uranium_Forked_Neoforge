# What is different from the original

[Uranium](https://github.com/zogey/Uranium) is written for Fabric. This page says what was changed to make it a NeoForge mod, and why each
thing was done the way it was. What the mod does for the player is unchanged.

Changed by the owner of this repository with an AI agent, from 31 December 2026 on. State: Uranium 0.1.2+test19 (their commit 89797ad), built with NeoForge 26.4.1.9-beta.

## Why native code and not a translation layer

There were two ways to get Uranium onto NeoForge without touching much of it:

- run the Fabric jar through a mod that translates Fabric to NeoForge, or
- keep both loaders in one source, with a small class in between that answers "is this mod loaded", "where is the config folder" and so on.

The first version of this port was the second kind. It was dropped, for these reasons.

**NeoForge's game is not Fabric's game.** NeoForge ships 822 patch files that change the game's own code. Uranium's mixins were written
against the unpatched game. A translation layer can rename a loader call. It cannot know that NeoForge moved the body of a method into a
new one, changed a type, or asks other mods a question in the middle of a method Uranium replaces. The mixin still applies, the game still
starts, and something NeoForge or another mod relies on silently no longer happens. Every case in the table below is of that kind, and none
of them is visible from the Fabric side.

**Uranium replaces a lot of the game.** It does 184 game methods itself (it marks them with `@StandsInFor`). Where NeoForge changed one of
those, only code written for NeoForge can do what NeoForge's version does. That has to be in the mod, at that place.

**A layer in between is code nobody needs here.** With one loader, a class whose only job is to choose between two loaders is a detour:
one more place to read, one more place to be wrong. The code now calls NeoForge directly (`state.shouldCheckWeakPower`, `PartEntity`,
`FMLPaths`), so what you read is what runs.

**Parts that only exist on Fabric have no meaning on NeoForge.** Fabric's renderer API, Mod Menu and Fabric API's armor layers are not
there. Carrying their code along, switched off, is dead weight that still has to be merged on every update.

**It can be checked.** With one code path, a script can compare every mixin with NeoForge's patches and say where they meet. With two
loaders and a layer, the same check has to guess which half runs.

The price: a new Uranium is not a drop-in. It has to be merged into this source and checked again. That work follows fixed steps
and is mostly done by the two scripts in `tools/neoforge/`, so it is the same every time.

## What was removed

| What | Why |
|---|---|
| Fabric's build (`build.py`, `libraries/`, `stubs/`, `fabric.mod.json`, the access widener) | NeoForge builds with Gradle and ModDevGradle, and opens classes with an access transformer (`resources/META-INF/accesstransformer.cfg`, the same lines translated). |
| The module `chunks.fabric_blocks` and `FabricBlocks`, `FabricLight`, `FabricShape` | They draw blocks that mods hand over through Fabric's renderer API. NeoForge has no such API. The one question still needed, "is this model the game's own", is in `GameModels`. |
| The Mod Menu entry and the Mods link in the options | Mod Menu is a Fabric mod. |
| The Fabric API half of `EntityLayerChecks` | It asked Fabric API which armor layers other mods added. |
| The Fabric mixin of `entities.names` | NeoForge handles names of mobs differently, see `entities.asked_names` below. |
| Six Fabric-only mods in `Checked` | They cannot be installed here. |

## What was changed, and why that way

Each row is a place where NeoForge's game differs from the one Uranium was written for.

| Where | What NeoForge does | What this version does |
|---|---|---|
| `SectionCompiler.compile` (meshing, timers) | Moves the body into a new `compile` with a list of extra renderers; the old one only hands over. | The mixins name the new method with its full signature. A hook on the old one would run, and find nothing to change. |
| `BlockScanUtils` (fixed trees) | Adds a position check to the block search, in new methods of the same names. | The mixin names NeoForge's methods and passes the position check on, so a mod's check is still asked. |
| The tab list and the HUD | Draws the HUD through its own layers, so the call Uranium hooked is gone. | The hook is on the thing that is drawn, not on the place that used to call it. |
| The packet queue (`chunks.arriving`) | Puts tasks of its own into the queue that hold no packet. | Only real chunk packets are counted. |
| `Level.dragonParts()` (`world.solid_mobs`) | Lets every mob have parts, not only the dragon (`PartEntity`). | `SolidMobs` reads `PartEntity` and its parent, as NeoForge's own search does. |
| Redstone (`world.redstone_wire`) | Lets a block decide whether it passes weak power on. | `WirePower` asks `state.shouldCheckWeakPower` at the place the game does. |
| Writing faces (`ItemFaces`, `BufferBuilderMixin`) | Lets a quad carry its own colors and normals. | `PlainFaces.isPlain` asks for them; a quad that has any goes the game's own way. |
| Names of mobs (`entities.asked_names`, new) | Asks other mods in every frame whether each mob shows a name, and builds the name for that. | The event gets a name that is put together only when a mod reads it. Every mod is still asked. |
| Tables of mobs (`entities.small_tables`, new) | Gives every mob a new table for other mods in every frame, with room for 16 entries. | It starts small and grows when a mod puts something in. |
| Counting a section's blocks (`generation.block_columns`) | Counts with `isEmpty()` in place of `isAir()`, so a mod's own kind of air is kept. | Uranium's own count does the same. |
| Face shapes of blocks (`world.block_shapes`) | Turns a face that is a whole square into the one shared full shape. | `BlockShapeCache` does the same three lines. |
| Animals between ticks (`entities.kept_states`) | Stores the partial tick in the render state, asks about the name and lets mods add to the state, every frame. | A reused state gets all three, every frame. |
| Loader calls | | `Mods` answers "is it loaded", name, version and files straight from NeoForge's mod list. Config folder and client check are NeoForge's own calls. |
| Mod file | | `neoforge.mods.toml`, with NeoForge as a required dependency from the oldest version a game was started on. |

The three rows on counting blocks, face shapes and animals between ticks were found by the second script below, after the port
already started and ran without an error. That is the argument for checking mechanically.

## How it is checked

- `tools/neoforge/native-check.py` looks for anything left of Fabric: files, words, mixins that are listed and missing or there and not
  listed, access lines and imports nobody uses.
- `tools/neoforge/neo-mixin-report.py` reads NeoForge's patch files and names every place where a patch meets a mixin or a method Uranium
  does itself. For this version that is 122 places. Each one has a line in `tools/neoforge/neo-verdicts.txt` saying whether NeoForge's
  change still happens and why. When Uranium or NeoForge changes such a place, its line is marked stale and has to be read again.

## What was tested

- The build, with no compiler warning.
- A dedicated server starts with the jar and loads no client class.
- A client on NeoForge 26.4.1.3-beta starts and runs a fixed benchmark world; its log has no error from Uranium, and the speed lies
  inside what the earlier two-loader jar shows on the same world.

- 0.1.2+test17h.hotfix1: the three menu changes were compared by hand with the version before, in Uranium's own menu (17 choices of
  Distant Range, the restart notice of Fixed Trees, dimmed sliders that stay). Same speed, no new error in the log.
- 0.1.2+test19: Saved Land asks NeoForge for the mods and their jars where the original asks Fabric. On the benchmark world it wrote its
  files, a start that compared them with freshly made land found 27049 pieces the same and none different, and the two starts after
  that had all distant land after 14 seconds where it took 49 before. A dedicated server starts. No new error in the log, and not slower
  than the version before (the update itself makes the land of High a little coarser, so the two are not the same work).
  By hand in the menu: the Saved Land slider, its tip, and that its value is kept; the new tip of High. The hint about ZGC
  stays away in a game that already runs with ZGC, as it should.

Not tested: the notes about Vulkan of 0.1.2+test19 (they show with OpenGL only), the fix for Radeon RX 400 and 500 cards of hotfix1, for lack of such a card (on another card it stays off, as it should),
the module `entities.kept_states` switched on (it is off by default, as in the original), and a world with a mod that has its
own air block.
