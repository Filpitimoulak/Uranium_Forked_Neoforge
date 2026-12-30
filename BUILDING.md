# Building Uranium

You need Java 25 (a JDK), Python 3, git and [Gradle](https://gradle.org) 9.9.4, all on the path. The first build needs the internet, because Gradle fetches Minecraft 26.4.1, Fabric Loader and their libraries. Later ones don't.

    python3 build.py

The jar is `build/uranium-26.4.1-<version>.jar`, or the file you name with `--out`. The version stands in `resources/fabric.mod.json`.

| Path | What it is |
|---|---|
| `src/` | All of the mod's code, for client and server |
| `resources/` | What goes into the jar as it is: texts, pictures, sounds, shaders, the lists of mixins, the license |
| `stubs/` | A few interfaces of Fabric API and Mod Menu, only for compiling. They never get into the jar |
| `libraries/` | The small Gradle project that fetches Minecraft |

The same source and the same JDK give a jar with the same content each time, except for `uranium/commit.txt` in it, which names the commit it was built from. In a folder without git it says "not known". The jar as a file, and so its checksum, is only the same if Python also uses the same zlib, because another one packs the same content differently.

To compare two jars by content, save this as `compare.py` and run `python3 compare.py A.jar B.jar`. It names every file that differs or is only in one of them:

```python
import sys, zipfile
a, b = ({n: z.read(n) for n in z.namelist() if n != 'uranium/commit.txt'} for z in map(zipfile.ZipFile, sys.argv[1:3]))
different = sorted(n for n in a.keys() | b.keys() if a.get(n) != b.get(n))
print('\n'.join(different) or f'the same content, {len(a)} files')
```

There are no tests in here yet.
