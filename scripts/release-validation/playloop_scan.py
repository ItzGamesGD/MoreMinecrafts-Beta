#!/usr/bin/env python3
"""Raw item source/use scan for the play-loop audit (2026-12-20). Writes build/playloop_scan.json.

Sources: recipe results, loot-table entries, villager/piglin trade 'sell', trial spawner loot refs, Java references in
source-type files. Uses: recipe ingredients (tags resolved), trade 'buy', research costs, quest tracker entries, Java
references in use-type files. Creative tabs and commands are not counted. The audit verdicts are made by hand from this.
"""
import json, os, re, collections

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
RES = os.path.join(ROOT, 'src/main/resources')
NS = 'moreminecrafts'
items = sorted(f[:-5] for f in os.listdir(os.path.join(RES, 'assets', NS, 'items')) if f.endswith('.json'))
ITEMS = set(items)
src = collections.defaultdict(set)
use = collections.defaultdict(set)

def ids_in(obj):
    out = []
    if isinstance(obj, str):
        for m in re.finditer(r'(#?)moreminecrafts:([a-z0-9_/]+)', obj):
            out.append(('#' if m.group(1) else '') + m.group(2))
    elif isinstance(obj, dict):
        for v in obj.values():
            out += ids_in(v)
    elif isinstance(obj, list):
        for v in obj:
            out += ids_in(v)
    return out

# tags
tags = collections.defaultdict(set)
for ns in os.listdir(os.path.join(RES, 'data')):
    tdir = os.path.join(RES, 'data', ns, 'tags', 'item')
    for dp, _, fs in os.walk(tdir):
        for f in fs:
            if f.endswith('.json'):
                name = ns + ':' + os.path.relpath(os.path.join(dp, f), tdir)[:-5]
                for v in json.load(open(os.path.join(dp, f))).get('values', []):
                    v = v['id'] if isinstance(v, dict) else v
                    tags[name].add(v)
def expand(tag, seen=None):
    seen = seen or set()
    out = set()
    for v in tags.get(tag, ()):
        if v.startswith('#'):
            if v[1:] not in seen:
                seen.add(v[1:]); out |= expand(v[1:], seen)
        elif v.startswith(NS + ':'):
            out.add(v.split(':', 1)[1])
    return out

def add_uses(obj, where):
    for t in ids_in(obj):
        if t.startswith('#'):
            for i in expand(NS + ':' + t[1:]):
                use[i].add(where + ' (tag #' + t[1:] + ')')
        elif t in ITEMS:
            use[t].add(where)
    # vanilla-namespace tags that contain our items
    for m in re.finditer(r'#(minecraft|c):([a-z0-9_/]+)', json.dumps(obj)):
        for i in expand(m.group(1) + ':' + m.group(2)):
            use[i].add(where + ' (tag #' + m.group(1) + ':' + m.group(2) + ')')

def rel(p):
    return os.path.relpath(p, ROOT)

for ns in os.listdir(os.path.join(RES, 'data')):
    base = os.path.join(RES, 'data', ns)
    for dp, _, fs in os.walk(base):
        for f in fs:
            if not f.endswith('.json'):
                continue
            p = os.path.join(dp, f)
            r = os.path.relpath(p, base)
            try:
                d = json.load(open(p, encoding='utf-8'))
            except Exception:
                continue
            kind = r.split('/')[0]
            where = ns + ':' + r[:-5]
            if kind == 'recipe':
                res = d.get('result')
                out = ids_in(res)
                for t in out:
                    if t in ITEMS:
                        src[t].add('recipe ' + where)
                ing = {k: v for k, v in d.items() if k != 'result'}
                add_uses(ing, 'recipe ' + where)
            elif kind == 'loot_table':
                for t in ids_in(d):
                    if t in ITEMS:
                        src[t].add('loot ' + where)
            elif kind in ('villager_trade', 'piglin_trade'):
                offer = d.get('offer', d)
                for t in ids_in(offer.get('sell', {})):
                    if t in ITEMS: src[t].add(kind + ' ' + where)
                add_uses({k: v for k, v in offer.items() if k != 'sell'}, kind + ' ' + where)
            elif kind == 'trial_spawner':
                for t in ids_in(d):
                    if t in ITEMS: src[t].add('trial_spawner ' + where)
            elif kind == 'research':
                for e in d.get('entries', []):
                    add_uses(e.get('costs', []), 'research ' + e.get('id', '?') + ' cost')
            elif kind == 'xp_quest':
                for q in d.get('quests', []):
                    add_uses(q.get('tracker', {}), 'quest ' + q['id'])
            elif kind == 'advancement':
                add_uses(d.get('criteria', {}), 'advancement ' + where + ' (criterion)')
            elif kind == 'tags':
                pass

# Java
JAVA = os.path.join(ROOT, 'src/main/java/dev/itzgamesgd/moreminecrafts')
mi = open(os.path.join(JAVA, 'registry/ModItems.java'), encoding='utf-8').read()
field = {}
for m in re.finditer(r'(\w+)\s*=\s*(?:register|material|fireResistantMaterial|core|simpleUtility|backpack|key)\(\s*"([a-z0-9_]+)"', mi):
    field[m.group(1)] = m.group(2)
for m in re.finditer(r'(\w+)_KEY\s*=\s*\n?\s*ResourceKey\.create\([^"]*"([a-z0-9_]+)"', mi):
    field[m.group(1)] = m.group(2)
for m in re.finditer(r'(\w+)\s*=\s*register\(dev\.itzgamesgd\.moreminecrafts\.special\.t3\.(\w+)\.ID', mi):
    t3 = open(os.path.join(JAVA, 'special/t3', m.group(2) + '.java'), encoding='utf-8').read()
    mm = re.search(r'ID\s*=\s*"([a-z0-9_]+)"', t3)
    if mm: field[m.group(1)] = mm.group(1)
for m in re.finditer(r'public static final Item (\w+) = Registry\.register\(\s*BuiltInRegistries\.ITEM,\s*(\w+)_KEY', mi):
    if m.group(2) in field: field[m.group(1)] = field[m.group(2)]
java_refs = collections.defaultdict(set)
for dp, _, fs in os.walk(JAVA):
    for f in fs:
        if not f.endswith('.java'):
            continue
        p = os.path.join(dp, f)
        r = os.path.relpath(p, JAVA)
        if r in ('registry/ModItems.java', 'test/LiveTestCommand.java') or 'CreativeTab' in f or 'ItemGroup' in f:
            continue
        s = open(p, encoding='utf-8').read()
        for m in re.finditer(r'ModItems\.([A-Z0-9_]+)', s):
            i = field.get(m.group(1))
            if i in ITEMS: java_refs[i].add(r)
        for m in re.finditer(r'"(?:moreminecrafts:)?([a-z0-9_]+)"', s):
            if m.group(1) in ITEMS and len(m.group(1)) > 5:
                java_refs[m.group(1)].add(r + ' (string)')
json.dump({'items': items, 'src': {k: sorted(v) for k, v in src.items()}, 'use': {k: sorted(v) for k, v in use.items()},
           'java': {k: sorted(v) for k, v in java_refs.items()}, 'fields': field},
          open(os.path.join(ROOT, 'build', 'playloop_scan.json'), 'w'), indent=1)
print(len(items), 'items;', sum(1 for i in items if i in src), 'with JSON source;', sum(1 for i in items if i in use), 'with JSON use;',
      sum(1 for i in items if i in java_refs), 'with Java refs')
