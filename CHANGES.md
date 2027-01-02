# What is different from the original

This branch is [Uranium](https://github.com/zogey/Uranium) for Fabric, 0.1.2+test19 (their commit 89797ad), with one addition: distant land
shows in replays of the [Flashback](https://github.com/Moulberry/Flashback) mod. Flashback itself isn't changed. It is a trial to show the
idea, not a release.

Changed by the owner of this repository with an AI agent, on 2 January 2027.

## How it works

1. `client/compat/Flashback.java` notices that the server in the game is a replay.
2. `client/distant/RecordedWorld.java` compares the ground of the first chunks with the explored land Uranium keeps of every world and
   server (`distant/LandMatch.java`). At least 80 % of it has to be exactly the same.
3. For a world of one's own, the seed and generator are read from its save and distant land is made from them
   (`distant/LandOrigin.java`). Of a server, what was explored there is shown.
4. Nothing is written into the explored land of that world while a replay runs.
5. `client/distant/ReplayLand.java` keeps distant land as it is at that moment of the replay, also when the camera is far away from the
   player who recorded. The server of the replay runs inside the game and has the recorded chunks. A chunk in which a block changes is
   read again after a second, and all others are looked through again and again, because of jumps in time.
   The chunks around the recorded player are kept loaded, wherever the camera is.
6. In a replay, Uranium's own Soft Changes are always on and take 0.7 instead of 0.35 seconds, so distant land fades from one state to the next.
7. In a replay, pieces of land that were made again after a change wait for each other, at most 1.5 seconds, so all levels of detail change together. Coming closer, the coarser land stays for up to 2 seconds until the finer one has the change, too.
8. In a replay, the land around the recorded player is kept ready at all levels of detail, as far as chunks were recorded, also at levels nobody sees at the moment. Only as long as distant land takes less than 60 % of its memory on the graphics card. A change is read after 0.1 seconds, and then at most once a second for each chunk.
9. The stored land of a world is as it was at the end of a recording, or later. So in a replay, distant land is only shown once the chunks of the replay were read, after 15 seconds at the latest. Only the server's chunks are read there, no longer those of the client. Land outside of what the replay has loaded at a moment still looks as it was seen last.
10. A jump in a replay is noticed by the time of the level: it goes back, or ahead by more than 10 ticks at once. After it, all changed chunks are read before anything is shown, and then the land changes without a fade. Finished land around the recorded player is kept for each moment that was shown, in up to 256 MB of memory (at most a sixteenth of what Java may use), and shown again at once when the land looks like that again. What was never shown has to be made first.
11. After a jump back in a replay, land that isn't made anew yet would show what comes later. It is taken away at all levels at once and made like land that is missing in the picture, so there can be a gap for a moment.
12. In a replay, ground that changed stays in memory until the replay is closed. It is never saved, so before, it was read from the files again after a while, as it was at the end of the recording. The test without a game shows that this happened and no longer does.
13. Keeping the land of other moments (number 10) is a setting now: Instant Replay Jumps, under Advanced in the LOD Settings, off at first. Off, everything else stays as described.

## What it can't do

- The start of the recording must have been explored with Uranium on the same computer.
- If the world needs data packs that the replay doesn't load, only its explored land is shown.
- In worlds with fixed trees, distant trees can stand elsewhere than in the real world.

## Tested

By hand on 2 January 2027, Minecraft 26.4.1, Flashback 0.50.1, Fabric API 0.169.2+26.4, Vulkan on an AMD RX 9070 XT: two recordings in a
singleplayer world, opened as replays in three sessions. The right world was found every time and distant land showed.

The game froze once, about two minutes into the first replay. The cause isn't known. It didn't happen again in the other two sessions, one
of them three minutes in the same replay.

Not tested: servers, the Nether and the End, and exporting a video.

Numbers 5 to 9 came later. They were tried by hand in more sessions the same day, far away from the recorded player while blocks were built and broken: distant land followed the replay.

The last state of numbers 10 to 13 has not run in a game yet. Without a game, it was tested that changed land shows at the coarser levels too, that the same land is recognised again, that changed land stays in memory,
and that the files of the explored land stay the same.
