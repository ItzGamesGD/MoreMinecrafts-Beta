"""Chest loot tables of the ST-11 final builds (owner decision 2026-12-16, section 1 of the interior prompt).

    mid          every middle-reward chest and the two side chests in each final room
    main_common  pools every main chest rolls (referenced by each main_<id>)
    main_<id>    main chest of one structure: main_common + that structure's theme pool

Item directions are decided; quantities of the theme pools (and the chances the owner left open: gold blocks, magma
cream, blaze rods, quartz) are PROVISIONAL (잠정) and listed as such in the design document and the PR.
st11_final.py loot writes them to src/main/resources/data/moreminecrafts/loot_table/chests/st11/.
"""
ID = 'moreminecrafts:chests/st11/'

# final id suffix -> structure letter (for the theme pools)
THEMES = {
    'chainhold': [('minecraft:iron_chain', 4, 8, 1.0), ('minecraft:gilded_blackstone', 2, 4, 1.0)],
    'ossuary': [('minecraft:bone_block', 3, 6, 1.0), ('minecraft:wither_skeleton_skull', 1, 1, 0.05)],
    'forgeworks': [('minecraft:iron_ingot', 6, 12, 1.0), ('minecraft:gold_ingot', 4, 8, 1.0)],
    'basalt_hamlet': [('minecraft:saddle', 1, 1, 0.40), ('minecraft:warped_fungus_on_a_stick', 1, 1, 0.30)],
    'beacon_harbor': [('minecraft:obsidian', 4, 8, 1.0), ('minecraft:respawn_anchor', 1, 1, 0.20)],
    'penal_galley': [('minecraft:iron_chain', 4, 8, 1.0), ('minecraft:gold_ingot', 4, 8, 1.0)],
    'barter_exchange': [('minecraft:gold_block', 1, 2, 1.0), ('minecraft:gold_ingot', 8, 16, 1.0)],
    'scriptorium_abbey': [('enchanted_book', 1, 2, 1.0), ('minecraft:book', 4, 8, 1.0)],
}


def _item(name, lo, hi, functions=()):
    fn = list(functions)
    if (lo, hi) != (1, 1):
        fn.insert(0, {'type': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}})
    e = {'type': 'minecraft:item', 'name': name}
    if fn:
        e['modifier'] = fn          # 26.3 loot JSON: "modifier" list of {"type": ...}; legacy "functions" is ignored
    return e


def _pool(entry, chance=1.0):
    p = {'rolls': 1, 'entries': [entry]}
    if chance < 1.0:
        p['condition'] = {'type': 'minecraft:random_chance', 'chance': chance}   # 26.3: "condition", legacy "conditions" is ignored
    return p


def _table(name, pools):
    return {'type': 'minecraft:chest', 'random_sequence': ID + name, 'pools': pools}


def _book(options):
    """A plain book that enchant_randomly turns into an enchanted book, as vanilla 26.x writes it (ancient_city
    swift_sneak book). options: one enchantment id or a list of ids. (set_enchantments on minecraft:enchanted_book
    left the book out of almost every roll in the 2026-12-16 GameTest.)"""
    return _item('minecraft:book', 1, 1, [{'type': 'minecraft:enchant_randomly', 'options': options}])


# scriptorium shelf books (PROVISIONAL list): one of these per roll, random level
LIBRARY_BOOKS = ['protection', 'fire_protection', 'feather_falling', 'unbreaking', 'efficiency', 'sharpness', 'power']


def _theme_pool(name, lo, hi, chance):
    if name == 'enchanted_book':     # lo..hi rolls, each one book from the library list
        p = {'rolls': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}, 'entries': [_book(['minecraft:' + e for e in LIBRARY_BOOKS])]}
        if chance < 1.0:
            p['condition'] = {'type': 'minecraft:random_chance', 'chance': chance}
        return p
    return _pool(_item(name, lo, hi), chance)


def tables():
    out = {}
    out['mid'] = _table('mid', [
        _pool(_item('minecraft:gold_ingot', 4, 12)),
        _pool(_item('minecraft:magma_cream', 2, 5), 0.6),
        _pool(_item('minecraft:blaze_rod', 1, 3), 0.5),
        _pool(_item('minecraft:quartz', 8, 16)),
        _pool(_item('minecraft:potion', 1, 1, [{'type': 'minecraft:set_potion', 'id': 'minecraft:fire_resistance'}]), 0.25),
        _pool(_book('minecraft:fire_protection'), 0.15),
        _pool(_item('moreminecrafts:enhancement_stone', 1, 2), 0.40),
    ])
    out['main_common'] = _table('main_common', [
        _pool(_item('moreminecrafts:enhancement_stone', 2, 4)),
        _pool(_item('minecraft:gold_block', 1, 2)),
        _pool(_item('minecraft:netherite_scrap', 1, 2), 0.20),
        _pool(_item('minecraft:ancient_debris', 1, 1), 0.12),
        _pool(_item('moreminecrafts:blazing_relic_core', 1, 1), 0.25),
    ])
    for key, theme in THEMES.items():
        name = 'main_' + key
        pools = [_pool({'type': 'minecraft:loot_table', 'value': ID + 'main_common'})]
        pools += [_theme_pool(n, lo, hi, ch) for (n, lo, hi, ch) in theme]
        out[name] = _table(name, pools)
    return out


# expected item rules for the GameTest (always / chance / count range), derived from the same data
def expectations():
    exp = {'mid': [('minecraft:gold_ingot', 4, 12, 1.0), ('minecraft:magma_cream', 2, 5, 0.6), ('minecraft:blaze_rod', 1, 3, 0.5),
                   ('minecraft:quartz', 8, 16, 1.0), ('minecraft:potion', 1, 1, 0.25), ('minecraft:enchanted_book', 1, 1, 0.15),
                   ('moreminecrafts:enhancement_stone', 1, 2, 0.40)]}
    common = [('moreminecrafts:enhancement_stone', 2, 4, 1.0), ('minecraft:gold_block', 1, 2, 1.0),
              ('minecraft:netherite_scrap', 1, 2, 0.20), ('minecraft:ancient_debris', 1, 1, 0.12),
              ('moreminecrafts:blazing_relic_core', 1, 1, 0.25)]
    for key, theme in THEMES.items():
        exp['main_' + key] = common + [('minecraft:enchanted_book' if n == 'enchanted_book' else n, lo, hi, ch) for (n, lo, hi, ch) in theme]
    return exp


def expectation_rules():
    """Per table and item: the count range of the item over one roll and how often it shows up.
    lo = sum of the always-rolled minimums, hi = sum of every maximum, chance = the single pool's chance when the item
    comes from exactly one pool that is not always rolled (else null: no frequency check)."""
    out = {}
    for table, rules in expectations().items():
        items = {}
        for (n, lo, hi, ch) in rules:
            it = items.setdefault(n, {'lo': 0, 'hi': 0, 'pools': []})
            it['lo'] += lo if ch >= 1.0 else 0
            it['hi'] += hi
            it['pools'].append(ch)
        out[ID + table] = {n: {'min': v['lo'], 'max': v['hi'],
                               'chance': v['pools'][0] if len(v['pools']) == 1 and v['pools'][0] < 1.0 else None}
                           for n, v in sorted(items.items())}
        # The mod's T1 progression (T1LootMixin -> T1Supply.filterLoot) removes rolled enchanted books from every
        # loot table except T1Balance.NATURAL_ENCHANTED_KEEP_CHANCE (0.5%) of single-enchantment books, so in game an
        # st11 book almost never reaches the chest. The rules follow production; whether st11 books are exempt or
        # replaced is an open owner question (ST11_FINAL_INTERIOR_2026-12-16.md).
        book = out[ID + table].get('minecraft:enchanted_book')
        if book:
            book.update(min=0, chance=None, filtered_by='T1Supply.filterLoot')
    return out
