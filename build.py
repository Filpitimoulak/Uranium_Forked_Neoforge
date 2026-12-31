#!/usr/bin/env python3
"""Builds Uranium from this folder:  build.py [--out FILE]   ->  uranium-26.4.1-<version>.jar

Needs Java 25, git and Gradle 9.9.4 on the path. Gradle only fetches Minecraft, Fabric Loader and their libraries (libraries/, or the project
of the tests where that is there), javac does the rest. The same source and the same JDK give a jar with the same content, but for uranium/commit.txt, which names the commit.
The jar as a file is only the same, checksum and all, if Python also uses the same zlib.
stubs/ holds what other mods' interfaces look like. It is only there for compiling and never gets into the jar.
"""
import argparse, json, os, re, shutil, subprocess, sys, tempfile, zipfile
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(HERE); TESTS = os.path.join(ROOT, 'tests')
inTests = os.path.exists(os.path.join(TESTS, 'build.gradle')); GRADLE = TESTS if inTests else os.path.join(HERE, 'libraries')
p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
p.add_argument('--out')
a = p.parse_args()
version = json.load(open(os.path.join(HERE, 'resources', 'fabric.mod.json')))['version']
out = os.path.abspath(a.out or os.path.join(ROOT if inTests else HERE, 'work' if inTests else 'build', f'uranium-26.4.1-{version}.jar'))
libraries = os.path.join(GRADLE, 'build', 'libraries.txt')
widener = os.path.join(HERE, 'resources', 'uranium.accesswidener'); used = os.path.join(GRADLE, '.gradle', 'uranium.accesswidener')
if not os.path.exists(libraries) or not os.path.exists(used) or open(used, 'rb').read() != open(widener, 'rb').read():
    # Gradle opens up Minecraft by the list in the jar it gets, so it gets one with nothing but ours.
    with tempfile.TemporaryDirectory() as t:
        copy = os.path.join(t, 'uranium-list.jar')
        with zipfile.ZipFile(copy, 'w') as w: w.writestr('uranium.accesswidener', open(widener, 'rb').read())
        subprocess.run(['gradle', '-q', 'librariesFile', f'-PuraniumJar={copy}'], cwd=GRADLE, check=True)
cp = [l for l in open(libraries).read().split('\n') if l and not re.search(r'/uranium[^/]*\.jar$|/build/(classes|resources)/', l)]
with tempfile.TemporaryDirectory() as t:
    files = []  # src is for every loader, src-fabric holds what only Fabric Loader gets (src-neoforge is built by build.gradle)
    for src in (os.path.join(HERE, 'src'), os.path.join(HERE, 'src-fabric')):
        for d, _, fs in os.walk(src):
            files += [os.path.join(d, f) for f in fs if f.endswith('.java')]
    classes = os.path.join(t, 'classes'); os.makedirs(classes)
    open(t + '/files', 'w').write('\n'.join(f'"{f}"' for f in sorted(files)))
    stubs = os.path.join(t, 'stubs'); os.makedirs(stubs)
    java = ['javac', '--release', '25', '-proc:none', '-nowarn', '-g', '-encoding', 'UTF-8']
    interfaces = [os.path.join(d, f) for d, _, fs in os.walk(os.path.join(HERE, 'stubs')) for f in fs if f.endswith('.java')]
    for step in (['-d', stubs, '-cp', ':'.join(cp)] + interfaces, ['-d', classes, '-cp', ':'.join(cp + [stubs]), '@' + t + '/files']):
        r = subprocess.run(java + step, capture_output=True, text=True)
        if r.returncode: sys.exit(r.stderr)
    os.makedirs(os.path.dirname(out), exist_ok=True); inside = {}
    for top in (os.path.join(HERE, 'resources'), classes):
        for d, _, fs in os.walk(top):
            for f in fs: inside[os.path.relpath(os.path.join(d, f), top)] = os.path.join(d, f)
    # for reports: which source this jar is made of
    def git(*c): return subprocess.run(['git', *c], cwd=HERE, capture_output=True, text=True).stdout.strip()
    commit = os.path.join(t, 'commit.txt'); open(commit, 'w').write((git('rev-parse', '--short=10', 'HEAD') or 'not known') + (' and changes' if git('status', '--porcelain', '--', '.') else '') + '\n')
    inside['uranium/commit.txt'] = commit
    with zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED) as w:
        for n in sorted(inside, key=lambda n: (n != 'META-INF/MANIFEST.MF', n)):
            i = zipfile.ZipInfo(n, (2026, 1, 1, 0, 0, 0)); i.compress_type = zipfile.ZIP_DEFLATED; i.external_attr = 0o644 << 16
            w.writestr(i, open(inside[n], 'rb').read())
print(out, version, len(inside), 'files')
