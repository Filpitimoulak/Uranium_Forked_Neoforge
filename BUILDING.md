# Building Uranium

You need Java 25 (a JDK) and git. The first build needs the internet, because Gradle fetches Minecraft 26.4.1 and NeoForge. Later ones don't.

    gradlew build

The jar is `build/libs/uranium-26.4.1-<version>.jar`. The version stands in `gradle.properties` as `mod_version`, NeoForge's as `neo_version`. `neo_oldest_version` is the oldest NeoForge the jar starts on, and only a start of the game on that version may lower it. `gradlew runClient` and `gradlew runServer` start the game with it.

| Path | What it is |
|---|---|
| `src/` | All of the mod's code, for client and server |
| `resources/` | What goes into the jar as it is: texts, pictures, sounds, shaders, the lists of mixins, the license, `META-INF/neoforge.mods.toml` and the access transformer |

The same source and the same JDK give a jar with the same content each time, except for `uranium/commit.txt` in it, which names the commit it was built from. In a folder without git it says "not known".

To compare two jars by content, save this as `compare.py` and run `python3 compare.py A.jar B.jar`. It names every file that differs or is only in one of them:

```python
import sys, zipfile
a, b = ({n: z.read(n) for n in z.namelist() if n != 'uranium/commit.txt'} for z in map(zipfile.ZipFile, sys.argv[1:3]))
different = sorted(n for n in a.keys() | b.keys() if a.get(n) != b.get(n))
print('\n'.join(different) or f'the same content, {len(a)} files')
```

There are no tests in here yet.
