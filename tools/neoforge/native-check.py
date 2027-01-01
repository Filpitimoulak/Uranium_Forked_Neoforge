"""Checks that a checkout of Uranium is NeoForge only, with nothing left of Fabric.

    python -I tools/neoforge/native-check.py <path to the checkout> [<upstream commit>]

With the upstream commit, unused imports are only named in files that differ from it: what upstream left over itself stays as it is,
so that the next update merges without a fight. Prints every finding and ends with 1 if there is one. Reads files only, changes nothing.
"""
import json
import pathlib
import re
import subprocess
import sys

root = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else '.').resolve()
findings = []


def found(kind, text):
    findings.append(f'{kind}: {text}')


def tracked():
    out = subprocess.check_output(['git', '-C', str(root), 'ls-files'], text=True)
    return [line for line in out.splitlines() if line]


# 1. Files and folders that only a Fabric build has.
for gone in ['src-fabric', 'src-neoforge', 'resources-neoforge', 'stubs', 'libraries', 'build.py', 'resources/fabric.mod.json',
             'resources/uranium.accesswidener', 'resources/META-INF/MANIFEST.MF', 'tools/neoforge/aw2at.py']:
    if (root / gone).exists():
        found('fabric file', gone)

# 2. Words of Fabric in what git tracks. ALLOWED are lines that name other people's versions or are no mod loader at all.
WORDS = re.compile(r'fabric|loom\b|accesswidener|modmenu|terraformers|build\.py|quilt', re.I)
ALLOWED = [
    ('README.md', 'sheeno123'),           # the table of other people's ports
    ('NOTICE.md', 'sheeno123'),
    ('README.md', ''),                    # says where the mod comes from and what is not in this version
    ('CHANGES.md', ''), ('tools/neoforge/', ''),  # the pages and scripts that explain and check the port
    ('LICENSE', ''), ('LICENSES/', ''),   # licence texts
]
for name in tracked():
    path = root / name
    if path.suffix in {'.png', '.ogg', '.jar', '.bin', '.comp'} or not path.is_file():
        continue
    try:
        lines = path.read_text(encoding='utf-8').splitlines()
    except UnicodeDecodeError:
        continue
    for number, line in enumerate(lines, 1):
        if WORDS.search(line) and not any(name.startswith(start) and part in line for start, part in ALLOWED):
            found('fabric word', f'{name}:{number}: {line.strip()[:120]}')

# 3. The loader layer of the first port must not come back.
for name in tracked():
    if name.endswith('.java'):
        text = (root / name).read_text(encoding='utf-8')
        for old in ['dev.uranium.loader', 'NeoforgeSpecific', 'GameDifferences', 'REPLACED_MIXINS', 'FabricLoader', '"fabricloader"']:
            if old in text:
                found('loader layer', f'{name}: {old}')
        if re.search(r'LoadingModList\.get\(\)', text):
            found('deprecated', f'{name}: LoadingModList.get(), use FMLLoader.getCurrent().getLoadingModList()')

# 4. Mixin lists: everything listed exists, everything that exists is listed, and the mod file names every list.
toml = (root / 'resources/META-INF/neoforge.mods.toml').read_text(encoding='utf-8')
configs = re.findall(r'\[\[\s*mixins\s*]]\s*config\s*=\s*"([^"]+)"', toml)
listed = set()
for config in configs:
    path = root / 'resources' / config
    if not path.exists():
        found('mixin list', f'{config} is named in neoforge.mods.toml and missing')
        continue
    data = json.loads(path.read_text(encoding='utf-8'))
    for key in ('mixins', 'client', 'server'):
        for entry in data.get(key, []):
            file = root / 'src' / (data['package'] + '.' + entry).replace('.', '/')
            file = file.with_suffix('.java')
            listed.add(file)
            if not file.exists():
                found('mixin list', f'{config}: {entry} has no file')
for path in (root / 'resources').glob('*.mixins.json'):
    if path.name not in configs:
        found('mixin list', f'{path.name} is not named in neoforge.mods.toml')
for folder in ['src/dev/uranium/mixin', 'src/dev/uranium/client/mixin']:
    for file in (root / folder).rglob('*.java'):
        text = file.read_text(encoding='utf-8')
        if re.search(r'^@Mixin\(', text, re.M) and file not in listed:
            found('mixin list', f'{file.relative_to(root)} is in no list')

# 5. Access lines nobody uses. KNOWN are classes that are only opened so that a field of their type can be read.
KNOWN = {'SectionToNodeMap', 'SharedBakedState', 'TextureCache', 'ClientState'}
source = '\n'.join(p.read_text(encoding='utf-8') for p in (root / 'src').rglob('*.java'))
for line in (root / 'resources/META-INF/accesstransformer.cfg').read_text(encoding='utf-8').splitlines():
    parts = line.split()
    if not parts or parts[0].startswith('#'):
        continue
    simple = parts[1].split('.')[-1].split('$')[-1]
    name = simple if len(parts) == 2 else re.match(r'[\w<>$]+', parts[2]).group(0)
    name = simple if name == '<init>' else name
    if name not in KNOWN and not re.search(r'\b%s\b' % re.escape(name), source):
        found('unused access line', line)

# 6. Imports nobody uses, in the files that are ours.
base = sys.argv[2] if len(sys.argv) > 2 else None
ours = None
if base:
    out = subprocess.check_output(['git', '-C', str(root), 'diff', '--name-only', base, '--', 'src'], text=True)
    ours = {(root / line).resolve() for line in out.splitlines() if line}
for file in (root / 'src').rglob('*.java'):
    if ours is not None and file.resolve() not in ours:
        continue
    text = file.read_text(encoding='utf-8')
    body = '\n'.join(line for line in text.splitlines() if not line.startswith('import '))
    for match in re.finditer(r'^import (static )?([\w.]+);$', text, re.M):
        name = match.group(2).split('.')[-1]
        if not re.search(r'\b%s\b' % re.escape(name), body):
            found('unused import', f'{file.relative_to(root)}: {match.group(2)}')

print('\n'.join(findings) if findings else 'NeoForge only: nothing found')
sys.exit(1 if findings else 0)
