"""Room, floor and reward annotations for the round-1 candidates A-E, measured after the fact (round 2).

The round-1 generators are left untouched: this module only reads a finished Build and returns the rooms the
round-2 checks measure (main hall / core room and the reward rooms), the plan levels and the reward positions.
"""
from st11_lib import AIR, short
from st11_metrics import mask_rect


def _keel_r(y):
    from cand_a_chainhold import keel_r
    return keel_r(y)


def _find(B, word, near=None, radius=None):
    hits = [p for p, s in B.b.items() if s != AIR and short(s) == word]
    if near is not None:
        hits = [p for p in hits if max(abs(p[0] - near[0]), abs(p[2] - near[2])) <= radius and abs(p[1] - near[1]) <= radius]
    return sorted(hits)


def _room(B, name, ko, kind, rect, floor_y, test=None, approximate=False):
    x0, z0, x1, z1 = rect
    return {'name': name, 'label_ko': ko, 'kind': kind, 'floor_y': floor_y,
            'cells': mask_rect(B.b, x0, z0, x1, z1, floor_y, test), 'approximate': approximate}


def annotate(B):
    """Returns {'rooms': [...], 'floors': [(label, y), ...], 'rewards': {name: (x, y, z)}, 'entrance': (x, y, z)}."""
    cid = getattr(B, 'base_cid', B.cid)
    vault = _find(B, 'vault')[0]
    rewards = {'reward_main': vault}
    if cid == 'a_chainhold':
        R, F1, F2 = 15, 22, 30
        rooms = [_room(B, 'main hall', '본당', 'core', (-R + 1, -R + 1, R - 1, R - 1), F1, lambda x, z: B.in_octo(x, z, R - 1)),
                 _room(B, 'treasury', '용골 보물고', 'reward', (-9, -9, 9, 9), 13,
                       lambda x, z: B.in_octo(x, z, _keel_r(14) - 2.2))]
        floors = [('둑길', 1), ('용골 보물고', 13), ('본당 F1', F1), ('본당 상층 F2', F2)]
    elif cid == 'b_ossuary':
        fire = _find(B, 'soul_campfire', near=(14, 3, 16), radius=12)[0]
        hx = fire[0] - 5
        rooms = [_room(B, 'ribcage camp', '갈비뼈 야영지', 'core', (hx - 7, 8, hx + 17, 23), 2),
                 _room(B, 'skull chamber', '두개골 보물방', 'reward', (vault[0] - 8, -58, vault[0] + 8, -38), vault[1] - 1,
                       lambda x, z: ((x - vault[0]) / 7.6) ** 2 + ((z + 45) / 8.0) ** 2 <= 1.0)]
        rewards['reward_mid'] = _find(B, 'chest', near=(14, 3, 16), radius=14)[0]
        floors = [('꼬리 부두', 1), ('갈비뼈 야영지', 2), ('두개골 보물방', vault[1] - 1), ('척추 길', 20)]
    elif cid == 'c_forgeworks':
        deck = 3
        rooms = [_room(B, 'foundry hall', '주조장', 'core', (-19, -42, 19, -18), deck),
                 _room(B, 'strongroom', '금고실(기울어짐)', 'reward', (vault[0] - 6, vault[2] - 10, vault[0] + 6, vault[2] + 1),
                       vault[1] - 1, approximate=True)]
        rewards['reward_mid'] = _find(B, 'chest', near=(0, 4, -24), radius=2)[0]
        floors = [('부두 · 갑판 · 주조장', deck), ('금고실', vault[1] - 1), ('크레인 운전실', 35)]
    elif cid == 'd_basalt_hamlet':
        cache = _find(B, 'chest', near=(22, 25, -14), radius=6)[0]
        rooms = [_room(B, 'eyrie hoard room', '독수리둥지 보물방', 'reward', (vault[0] - 6, vault[2] - 4, vault[0] + 6, vault[2] + 8), vault[1] - 1),
                 _room(B, "herder's cache pavilion", '목동 은닉 정자', 'core', (cache[0] - 5, cache[2] - 5, cache[0] + 5, cache[2] + 5), cache[1] - 1)]
        rewards['reward_mid'] = cache
        floors = [('부두', 2), ('낮은 다리', 17), ('목동 은닉 정자', cache[1] - 1), ('높은 다리', 32), ('독수리둥지', vault[1] - 1)]
    elif cid == 'e_beacon_harbor':
        G = 47
        rooms = [_room(B, "keeper's vault", '등대지기 금고방', 'reward', (-6, -6, 6, 6), vault[1] - 1, lambda x, z: x * x + z * z <= 4.5 ** 2),
                 _room(B, 'lantern room', '등실', 'core', (-5, -5, 5, 5), G, lambda x, z: B.in_octo(x, z, 4.5))]
        floors = [('둘레 갑판', 4), ('등대지기 금고방', vault[1] - 1), ('등실 회랑', G)]
    else:
        raise KeyError(cid)
    return {'rooms': rooms, 'floors': floors, 'rewards': rewards, 'entrance': tuple(B.markers['entrance'])}
