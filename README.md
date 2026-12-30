# Uranium

One mod for performance on Minecraft 26.4.1 Fabric. You usually need like ten different mods to get good FPS because each one only fixes its own part, so we are putting all of that in Uranium and it should still feel like vanilla when you play.

There is more than FPS in it though. Distant Land shows terrain way past your render distance, there are new menus and you can zoom too.

**Distant Land is off when you start for the first time.** Turn it on in Options, Video Settings, Uranium Settings, LOD Settings, Distant Land. With Uranium's own menus it's Options, Video Settings, LOD Settings, Distant Land.

**Its still in testing** so expect some bugs and please backup your world first.

## Install

Get Fabric Loader 0.20 or newer for 26.4.1 (with Java 25) and put the jar in your mods folder, but remove the old Uranium jar if you had one before.

Fabric API isnt needed for Uranium itself. Sodium and Lithium can stay because Uranium just turns off its own parts that would do the same thing twice.

## Found a bug?

Tell us in the issues with the Bug form, and a `latest.log` plus a screenshot helps us a lot. In [CONTRIBUTING.md](CONTRIBUTING.md) we wrote how you can find which part is causing it.

If its something dangerous like stealing a login then dont post it in the issues, use [SECURITY.md](SECURITY.md) for that.

## Building

Run `python3 build.py`, everything you need before that is in [BUILDING.md](BUILDING.md).

## License

[LGPL-3.0-only](COPYING.LESSER), and things that come from other people are listed in [NOTICE.md](NOTICE.md).

Uranium is not an official Minecraft product and Mojang and Microsoft have nothing to do with it.
