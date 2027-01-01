"""Names every place where a mixin of Uranium meets a change that NeoForge made to the game.

    python -I tools/neoforge/neo-mixin-report.py <checkout> [--all]

NeoForge ships its changes to the game as patch files (patches/ in neoforge-<version>-userdev.jar). This reads them, finds the method each
change lies in, and compares that with what Uranium's mixins hook:

  HOOKED    NeoForge changed the method a mixin hooks.
  SAME NAME NeoForge added a method of the same name to that class, and the mixin names its method without a signature.
  CALLEE    A mixin takes the place of a call (Redirect, WrapOperation, WrapWithCondition), and NeoForge changed the method that is called.
  MISSING   The method a mixin or a @StandsInFor names is not in NeoForge's game at all.
  STANDS IN Uranium does a method of the game itself (it says so with @StandsInFor), and NeoForge changed that method. What NeoForge
            added there never runs unless Uranium's own code does the same.

A change inside a lambda or a local class counts for the method around it too.

Every finding has an id. A finding is settled by a line "<id> <ok|changed|lost>: <why>" in neo-verdicts.txt beside this script, written after
reading the change and Uranium's code at that place:

  ok       NeoForge's change still happens with Uranium's code as upstream wrote it.
  changed  It would have been lost, and the port changed Uranium's code so that it still happens. The why names the file.
  lost     It is lost and not repaired yet. These are printed every time, and the script ends with 1 while there is one.

Without --all only findings that are open or lost are printed. A verdict whose finding is gone (the patch or the mixin changed) is named as
STALE, so it gets read again instead of being trusted.

Limit: it sees mixins, the calls they name and what @StandsInFor names. Code of Uranium that copies a piece of the game without saying so
is not seen. Upstream's rule is that every such copy carries @StandsInFor, and a new one without it is a fault to report to them.
"""
import hashlib
import pathlib
import re
import sys
import zipfile

root = pathlib.Path(sys.argv[1]).resolve()
show_all = '--all' in sys.argv
props = dict(line.split('=', 1) for line in (root / 'gradle.properties').read_text().splitlines() if '=' in line)
neo = props['neo_version'].strip()
sources = zipfile.ZipFile(root / f'build/moddev/artifacts/minecraft-patched-{neo}-sources.jar')
caches = pathlib.Path.home() / '.gradle/caches/modules-2/files-2.1/net.neoforged/neoforge' / neo
userdev = zipfile.ZipFile(next(caches.rglob(f'neoforge-{neo}-userdev.jar')))
verdict_file = root / 'tools/neoforge/neo-verdicts.txt'

DECLARATION = re.compile(
    r'^\s*(?:@[\w.]+(?:\([^)]*\))?\s+)*(?:(?:public|protected|private|static|final|abstract|default|synchronized|native)\s+)*'
    r'(?:<[^>]+>\s+)?(?:[\w.<>\[\],?@ ]+?\s+)?(\w+)\s*\([^;]*$'
)
NOT_METHODS = {'if', 'for', 'while', 'switch', 'catch', 'return', 'new', 'synchronized', 'try', 'else', 'throw', 'assert', 'super', 'this'}


def methods_of(lines):
    """(name, first line, last line) of every method, lines counted from 0. Rough: braces are counted, strings are not parsed."""
    found, open_methods, depth = [], [], 0
    for number, line in enumerate(lines):
        code = re.sub(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//.*', '', line)
        match = DECLARATION.match(code)
        if match and match.group(1) not in NOT_METHODS and not code.strip().startswith(('return', 'new ', '}', '.', '?', ':', '&&', '||', '+')):
            if not open_methods or depth <= open_methods[-1][2] + 1 or True:
                pending = (match.group(1), number, depth)
                if '{' in code or not code.rstrip().endswith(';'):
                    open_methods.append(pending)
        depth += code.count('{') - code.count('}')
        while open_methods and depth <= open_methods[-1][2] and number > open_methods[-1][1]:
            name, first, _ = open_methods.pop()
            found.append((name, first, number))
    return found


_classes = {}


def game_class(path):
    """path like net/minecraft/world/level/SignalGetter -> (lines, methods, hunks) or None."""
    if path not in _classes:
        try:
            lines = sources.read(path + '.java').decode('utf-8').splitlines()
        except KeyError:
            _classes[path] = None
            return None
        hunks = []
        try:
            patch = userdev.read(f'patches/{path}.java.patch').decode('utf-8')
        except KeyError:
            patch = ''
        for hunk in re.split(r'^@@.*@@.*$', patch, flags=re.M)[1:]:
            body = [l for l in hunk.strip('\n').split('\n')]
            new_side = [l[1:] for l in body if l[:1] in ' +']
            added = [l[1:] for l in body if l[:1] == '+']
            removed = [l[1:] for l in body if l[:1] == '-']
            at = locate(lines, new_side)
            if at is None:
                continue
            # the lines that are really new or sit where something was taken out
            offset, touched = 0, []
            for l in body:
                if l[:1] == '+':
                    touched.append(at + offset)
                if l[:1] == '-':
                    touched.append(at + offset)
                if l[:1] in ' +':
                    offset += 1
            hunks.append((touched or [at], added, removed))
        _classes[path] = (lines, methods_of(lines), hunks)
    return _classes[path]


def locate(lines, block):
    block = [l for l in block]
    if not block:
        return None
    for start in range(len(lines) - len(block) + 1):
        if lines[start] == block[0] and lines[start:start + len(block)] == block:
            return start
    return None


def enclosing(methods, line):
    """Every method around the line: a change inside a lambda or a local class is also a change of the method that holds it."""
    return {name for name, first, last in methods if first <= line <= last}


findings = {}


def add(kind, mixin, where, text, hook=''):
    """One finding for each place and change; every mixin that meets it is listed under it, with how it hooks."""
    key = hashlib.sha1(f'{kind}|{where}|{text}'.encode()).hexdigest()[:8]
    findings.setdefault(key, (kind, where, text, set()))[3].add(f'{mixin}  {hook}'.rstrip())


def resolve(simple, imports, package):
    outer = simple.split('.')[0]
    full = imports.get(outer, package + '.' + outer)
    return full.replace('.', '/') + ('$' + '$'.join(simple.split('.')[1:]) if '.' in simple else '')


for file in sorted((root / 'src').rglob('*.java')):
    text = file.read_text(encoding='utf-8')
    head = re.search(r'@Mixin\(([^)]*)\)', text)
    if not head:
        continue
    package = re.search(r'^package ([\w.]+);', text, re.M).group(1)
    imports = {m.group(1).split('.')[-1]: m.group(1) for m in re.finditer(r'^import ([\w.]+);', text, re.M)}
    targets = [resolve(name, imports, package) for name in re.findall(r'([\w.]+)\.class', head.group(1))]
    targets += [t.replace('.', '/') for t in re.findall(r'"([\w.$]+)"', head.group(1))]
    mixin = str(file.relative_to(root / 'src')).replace('\\', '/')[:-5]
    for annotation in re.finditer(r'@(Inject|WrapOperation|ModifyExpressionValue|Redirect|WrapMethod|ModifyVariable|ModifyArg|ModifyArgs|'
                                  r'ModifyReturnValue|WrapWithCondition|ModifyConstant|ModifyReceiver)\s*\(', text):
        # the whole annotation, to its closing bracket
        depth, end = 0, annotation.end() - 1
        while True:
            depth += {'(': 1, ')': -1}.get(text[end], 0)
            end += 1
            if depth == 0:
                break
        body = text[annotation.start():end]
        at = re.search(r'@At\(\s*(?:value\s*=\s*)?"(\w+)"', body)
        replaces = annotation.group(1) in ('Redirect', 'WrapOperation', 'WrapWithCondition', 'WrapMethod') or 'cancellable = true' in body
        hook = f'{annotation.group(1)} {at.group(1) if at else ""}'.strip() + (', can leave the game\'s code out' if replaces else ', only adds')
        named = re.search(r'method\s*=\s*(\{[^}]*\}|"[^"]*")', body)
        names = re.findall(r'"([^"]+)"', named.group(1)) if named else []
        callees = re.findall(r'target\s*=\s*"L([\w/$]+);(\w+|<init>)\(', body)
        for target in targets:
            game = game_class(target.split('$')[0])
            if game is None:
                continue
            lines, methods, hunks = game
            for full_name in names:
                name = full_name.split('(')[0]
                if name in ('*', '<clinit>') or name.startswith(('lambda$', '/')) or name.endswith('*'):
                    continue
                wanted = target.split('/')[-1].split('$')[-1] if name == '<init>' else name
                own = [m for m in methods if m[0] == wanted]
                if not own:
                    add('MISSING', mixin, f'{target}.{name}', 'no method of this name in NeoForge\'s game', hook)
                    continue
                for touched, added, removed in hunks:
                    if any(wanted in enclosing(methods, line) for line in touched):
                        add('HOOKED', mixin, f'{target}.{name}', '\n'.join(['- ' + l.strip() for l in removed] + ['+ ' + l.strip() for l in added]), hook)
                    if '(' not in full_name and any(DECLARATION.match(l) and DECLARATION.match(l).group(1) == wanted for l in added):
                        add('SAME NAME', mixin, f'{target}.{name}', '\n'.join('+ ' + l.strip() for l in added if DECLARATION.match(l)), hook)
        if annotation.group(1) in ('Redirect', 'WrapOperation', 'WrapWithCondition'):
            for owner, callee in callees:
                game = game_class(owner.split('$')[0])
                if game is None:
                    continue
                lines, methods, hunks = game
                wanted = owner.split('/')[-1].split('$')[-1] if callee == '<init>' else callee
                for touched, added, removed in hunks:
                    if any(wanted in enclosing(methods, line) for line in touched):
                        add('CALLEE', mixin, f'{owner}.{callee}', '\n'.join(['- ' + l.strip() for l in removed] + ['+ ' + l.strip() for l in added]), hook)

# Uranium names the game methods it does itself with @StandsInFor. What NeoForge changed in one of those never runs unless Uranium's own code does it too.
for file in sorted((root / 'src').rglob('*.java')):
    text = file.read_text(encoding='utf-8')
    for block in re.finditer(r'@StandsInFor\s*\(([^)]*)\)', text):
        for full in re.findall(r'"([\w.$]+)"', block.group(1)):
            owner, name = full.rsplit('.', 1)
            parts = owner.split('.')
            first = next((i for i, part in enumerate(parts) if part[:1].isupper()), len(parts) - 1)
            path = '/'.join(parts[:first + 1]).split('$')[0]
            if name in ('static', '<clinit>'):
                continue
            game = game_class(path)
            here = str(file.relative_to(root / 'src')).replace('\\', '/')[:-5]
            if game is None:
                add('MISSING', here, full, 'no such class in NeoForge\'s game', 'StandsInFor')
                continue
            lines, methods, hunks = game
            wanted = parts[-1].split('$')[-1] if name == '<init>' else name
            if not any(m[0] == wanted for m in methods):
                add('MISSING', here, full, 'no method of this name in NeoForge\'s game', 'StandsInFor')
            for touched, added, removed in hunks:
                if any(wanted in enclosing(methods, line) for line in touched):
                    add('STANDS IN', here, full, '\n'.join(['- ' + l.strip() for l in removed] + ['+ ' + l.strip() for l in added]), 'StandsInFor, own code instead of the game\'s')

verdicts = {}
if verdict_file.exists():
    for line in verdict_file.read_text(encoding='utf-8').splitlines():
        match = re.match(r'([0-9a-f]{8}) (ok|changed|lost): (.+)', line)
        if match:
            verdicts[match.group(1)] = match.group(2) + ': ' + match.group(3)

open_count = 0
for key, (kind, where, text, mixins) in sorted(findings.items(), key=lambda item: (item[1][1], item[1][0], item[0])):
    lost = verdicts.get(key, '').startswith('lost')
    if key in verdicts and not lost and not show_all:
        continue
    open_count += key not in verdicts or lost
    print(f'{key} {kind}  {where}' + (f'\n         verdict {verdicts[key]}' if key in verdicts else ''))
    print('\n'.join('         by ' + m for m in sorted(mixins)))
    print('\n'.join('            ' + l for l in text.split('\n')[:40]))
for key in sorted(set(verdicts) - set(findings)):
    print(f'{key} STALE verdict, its finding is gone: {verdicts[key]}')
    open_count += 1
print(f'{len(findings)} findings, {len(findings) + len(set(verdicts) - set(findings)) - open_count} settled, {open_count} open or lost (NeoForge {neo})')
sys.exit(1 if open_count else 0)
