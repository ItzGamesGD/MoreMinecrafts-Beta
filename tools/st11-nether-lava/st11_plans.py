"""Per-floor plans and a cut section for ST-11 candidates (tool renders from the template cells, NOT in-game captures).

plans()   one panel per floor level: walls, floor, equipment, stairs/ladders, openings to lower levels, the lava sea;
          room outlines with Korean labels; the checked player route (walk_check path) and, where a candidate gives
          one, the inhabitants' daily round (waypoints, drawn dashed; not path-checked).
section() orthographic view of the cut face: every cell on the cut plane, then what lies behind it (shaded by depth);
          room labels and the player route projected onto the plane.
"""
from pathlib import Path

from st11_lib import AIR, is_full, short
from st11_preview import Palette

FONT = '/usr/share/fonts/opentype/unifont/unifont.otf'
ROOM_COLS = [(235, 120, 90), (240, 190, 80), (120, 200, 120), (110, 170, 235), (200, 140, 230), (90, 210, 200),
             (235, 150, 180), (180, 200, 90), (250, 160, 60), (150, 150, 240)]
BG = (28, 22, 24)
LAVA = (120, 46, 14)
TB = 42          # panel title bar height


def _font(size):
    from PIL import ImageFont
    try:
        return ImageFont.truetype(FONT, size)
    except OSError:
        return ImageFont.load_default()


def _n(st):
    return short(st) if st and st != AIR else ''


def _mixc(a, b, t):
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3))


def _label(d, xy, text, font, fill=(255, 250, 235), bg=(0, 0, 0)):
    x, y = xy
    box = d.textbbox((x, y), text, font=font, anchor='mm')
    d.rectangle((box[0] - 3, box[1] - 2, box[2] + 3, box[3] + 2), fill=bg)
    d.text((x, y), text, font=font, fill=fill, anchor='mm')


def plans(cells, info, out_png, texdir=None, scale=None, cols=2):
    """cells: {(x, y, z): state} authored frame. info: {'title', 'rooms', 'floors': [(label, y)], 'routes': {...},
    'markers': {name: (x, y, z)}, 'inhabitant': [(x, y, z), ...] (optional)}."""
    from PIL import Image, ImageDraw
    pal = Palette(texdir)
    solid = {p: s for p, s in cells.items() if s != AIR}
    xs = [p[0] for p in solid]; zs = [p[2] for p in solid]
    x0, x1, z0, z1 = min(xs) - 2, max(xs) + 2, min(zs) - 2, max(zs) + 2
    if info.get('crop'):
        cx0, cz0, cx1, cz1 = info['crop']
        x0, z0, x1, z1 = max(x0, cx0), max(z0, cz0), min(x1, cx1), min(z1, cz1)
    W, H = x1 - x0 + 1, z1 - z0 + 1
    s = scale or max(5, min(10, 720 // max(W, H)))
    floors = sorted(info['floors'], key=lambda f: f[1])
    font, small, big = _font(16), _font(16), _font(32)
    panels = []
    rooms = info['rooms']
    rcol = {r['name']: ROOM_COLS[i % len(ROOM_COLS)] for i, r in enumerate(rooms)}
    for k, (label, fy) in enumerate(floors):
        nxt = floors[k + 1][1] if k + 1 < len(floors) else 10 ** 6
        img = Image.new('RGB', (W * s, H * s + TB), BG)
        d = ImageDraw.Draw(img)
        room_at = {}
        for r in rooms:
            if r['floor_y'] == fy:
                for (x, z) in r['cells']:
                    room_at[(x, z)] = r['name']
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                f, a1, a2 = cells.get((x, fy, z)), cells.get((x, fy + 1, z)), cells.get((x, fy + 2, z))
                n1 = _n(a1)
                col = None
                has_floor = f and f != AIR and not any(w in _n(f) for w in ('lava', 'fire'))
                if is_full(a1) and is_full(a2):
                    col = _mixc(pal.colors(a1)[1], (52, 48, 54), 0.8)
                elif n1 and ('stairs' in n1 or 'ladder' in n1 or 'scaffolding' in n1):
                    col = (70, 175, 90)
                elif has_floor and n1 and 'door' in n1 and 'trap' not in n1:
                    col = (230, 230, 230)
                elif has_floor and n1:
                    col = _mixc(pal.colors(a1)[0], (255, 140, 40), 0.25)
                elif has_floor:
                    base = _mixc(pal.colors(f)[0], (238, 232, 220), 0.75)
                    if (x, z) in room_at:
                        base = _mixc(base, rcol[room_at[(x, z)]], 0.35)
                    col = base
                elif n1:
                    col = (86, 84, 98)          # roof or ceiling of a lower part, no floor at this level
                else:
                    depth = None
                    for dy in range(1, 40):
                        q = cells.get((x, fy - dy, z))
                        if q and q != AIR:
                            depth = dy
                            hit = q
                            break
                        if fy - dy <= 0 and q is None:
                            break
                    if depth is not None and 'lava' not in _n(hit):
                        col = _mixc(pal.colors(hit)[0], BG, min(0.85, 0.35 + depth * 0.04))
                    else:
                        col = LAVA
                X, Y = (x - x0) * s, (z - z0) * s + TB
                d.rectangle((X, Y, X + s - 1, Y + s - 1), fill=col)
        # room outlines
        for r in rooms:
            if r['floor_y'] != fy:
                continue
            cs = set(map(tuple, r['cells']))
            c = rcol[r['name']]
            w = 3 if r['kind'] == 'core' else 2
            for (x, z) in cs:
                X, Y = (x - x0) * s, (z - z0) * s + TB
                if (x - 1, z) not in cs: d.line((X, Y, X, Y + s), fill=c, width=w)
                if (x + 1, z) not in cs: d.line((X + s, Y, X + s, Y + s), fill=c, width=w)
                if (x, z - 1) not in cs: d.line((X, Y, X + s, Y), fill=c, width=w)
                if (x, z + 1) not in cs: d.line((X, Y + s, X + s, Y + s), fill=c, width=w)
        # inhabitants' round (dashed cyan) and the player's checked route (red / yellow)
        inh = info.get('inhabitant') or []
        pts = [p for p in inh if fy < p[1] <= nxt]
        for a, b in zip(inh, inh[1:]):
            if fy < a[1] <= nxt and fy < b[1] <= nxt:
                A = ((a[0] - x0 + .5) * s, (a[2] - z0 + .5) * s + TB); Bp = ((b[0] - x0 + .5) * s, (b[2] - z0 + .5) * s + TB)
                n = max(1, int(((A[0] - Bp[0]) ** 2 + (A[1] - Bp[1]) ** 2) ** .5 // 8))
                for i in range(0, n, 2):
                    t0, t1 = i / n, min(1, (i + 1) / n)
                    d.line((A[0] + (Bp[0] - A[0]) * t0, A[1] + (Bp[1] - A[1]) * t0, A[0] + (Bp[0] - A[0]) * t1,
                            A[1] + (Bp[1] - A[1]) * t1), fill=(60, 230, 255), width=3)
        for name, colr in (('reward_mid', (255, 220, 60)), ('reward_main', (255, 60, 60))):
            path = (info.get('routes') or {}).get(name)
            if not path:
                continue
            seg = []
            for p in path + [None]:
                if p is not None and fy < p[1] <= nxt:
                    seg.append(((p[0] - x0 + .5) * s, (p[2] - z0 + .5) * s + TB))
                    continue
                if len(seg) > 1:
                    d.line(seg, fill=colr, width=3 if name == 'reward_main' else 2, joint='curve')
                seg = []
        for name, (mx, my, mz) in (info.get('markers') or {}).items():
            if not (fy < my <= nxt):
                continue
            X, Y = (mx - x0 + .5) * s, (mz - z0 + .5) * s + TB
            c = {'entrance': (80, 255, 120), 'reward_mid': (255, 220, 60), 'reward_main': (255, 60, 60)}.get(name, (255, 255, 255))
            d.ellipse((X - 7, Y - 7, X + 7, Y + 7), outline=(0, 0, 0), fill=c, width=2)
            t = {'entrance': '입구', 'reward_mid': '중간 보상', 'reward_main': '최종 보상'}.get(name, name)
            box = d.textbbox((X + 10, Y), t, font=small, anchor='lm')
            d.rectangle((box[0] - 3, box[1] - 2, box[2] + 3, box[3] + 2), fill=(0, 0, 0))
            d.text((X + 10, Y), t, font=small, fill=c, anchor='lm')
        for r in rooms:
            if r['floor_y'] != fy or not r['cells']:
                continue
            cx = sum(c[0] for c in r['cells']) / len(r['cells']); cz = sum(c[1] for c in r['cells']) / len(r['cells'])
            _label(d, ((cx - x0 + .5) * s, (cz - z0 + .5) * s + TB), r['label_ko'] + (' ★' if r['kind'] == 'core' else ''), font,
                   fill=rcol[r['name']])
        d.rectangle((0, 0, W * s, TB - 1), fill=(10, 8, 10))
        d.text((6, 3), label, font=font, fill=(255, 235, 210))
        d.text((6, 22), '바닥 y=%d (월드 y=%d), 다음 층 전까지의 표식 포함' % (fy, 31 + fy), font=font, fill=(190, 185, 180))
        panels.append(img)
    pw, ph = max(p.size[0] for p in panels), max(p.size[1] for p in panels)
    rows = -(-len(panels) // cols)
    SW = max(pw * cols + 12 * (cols + 1), 1100)
    probe = ImageDraw.Draw(Image.new('RGB', (8, 8)))
    notes = [('층별 평면도 — 도구 렌더(인게임 캡처 아님). 각 층: 바닥 블록 높이 y, 걷는 높이 y+1~y+2를 위에서 본 모습',
              (200, 195, 190))]
    notes += [(n, c) for n, c in ((info.get('crop_note'), (200, 195, 190)), (info.get('note'), (255, 170, 150))) if n]
    lines = []
    for n, c in notes:
        cur = ''
        for ch in n:
            if probe.textlength(cur + ch, font=small) > SW - 30:
                lines.append((cur, c))
                cur = ''
            cur += ch
        lines.append((cur, c))
    head = 96 + 22 * len(lines)
    sheet = Image.new('RGB', (SW, ph * rows + 12 * (rows + 1) + head), (12, 10, 12))
    d = ImageDraw.Draw(sheet)
    d.text((14, 8), info['title'], font=big, fill=(255, 230, 200))
    for i, (ln, c) in enumerate(lines):
        d.text((14, 44 + 22 * i), ln, font=small, fill=c)
    legend = [((80, 255, 120), '입구'), ((255, 60, 60), '최종 보상 동선(검사 경로)'), ((255, 220, 60), '중간 보상 동선'),
              ((60, 230, 255), '거주자 일과(점선, 경유점)'), ((70, 175, 90), '계단/사다리'), ((230, 140, 60), '설비/가구'),
              (LAVA, '용암/아래층 없음'), ((52, 48, 54), '벽'), ((238, 232, 220), '바닥(방 색조)'),
              ((86, 84, 98), '아래 부분의 지붕·천장')]
    x, y = 14, 48 + 22 * len(lines)
    for c, t in legend:
        wdt = 30 + int(d.textlength(t, font=small))
        if x + wdt > SW - 10:
            x, y = 14, y + 22
        d.rectangle((x, y, x + 16, y + 16), fill=c)
        d.text((x + 22, y), t, font=small, fill=(230, 225, 220))
        x += wdt
    for i, p in enumerate(panels):
        r, c = divmod(i, cols)
        sheet.paste(p, (12 + c * (pw + 12), head + 12 + r * (ph + 12)))
    Path(out_png).parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_png, optimize=True)
    return out_png


def section(cells, info, out_png, texdir=None, axis='x', at=0, keep='+', scale=8, depth=12):
    """Cut along the plane axis = at, keep the half on the `keep` side and look at the cut face from the removed side
    (axis 'x', keep '+': the west half is removed and the face is seen from the west, north on the left)."""
    from PIL import Image, ImageDraw
    pal = Palette(texdir)
    solid = {p: s for p, s in cells.items() if s != AIR}
    ys = [p[1] for p in solid]
    us = [p[2] if axis == 'x' else p[0] for p in solid]
    u0, u1, y0, y1 = min(us) - 2, max(us) + 2, min(ys) - 1, max(ys) + 2
    if info.get('crop'):
        cx0, cz0, cx1, cz1 = info['crop']
        lo, hi = (cz0, cz1) if axis == 'x' else (cx0, cx1)
        u0, u1 = max(u0, lo), min(u1, hi)
    y0 = max(y0, -8)
    sign = 1 if keep == '+' else -1

    def P(u, y, k):
        a = at + sign * k
        return (a, y, u) if axis == 'x' else (u, y, a)
    W, H = u1 - u0 + 1, y1 - y0 + 1
    top_bar = 52
    flip = (axis, keep) in (('x', '-'), ('z', '+'))
    side = {('x', '+'): '서쪽 절반 제거·서쪽에서 봄(왼쪽=북)', ('x', '-'): '동쪽 절반 제거·동쪽에서 봄(왼쪽=남)',
            ('z', '+'): '북쪽 절반 제거·북쪽에서 봄(왼쪽=동)', ('z', '-'): '남쪽 절반 제거·남쪽에서 봄(왼쪽=서)'}[(axis, keep)]
    head1 = '%s — 단면 %s=%d (도구 렌더)' % (info['title'], axis, at)
    head2 = '%s. 빨간 선: 최종 보상 동선 투영, 주황 선: 용암 수면' % side
    font = _font(16)
    probe = ImageDraw.Draw(Image.new('RGB', (8, 8)))
    need = max(probe.textlength(head1, font=font), probe.textlength(head2, font=font)) + 14

    def SX(u):
        return (u1 - u) if flip else (u - u0)
    img = Image.new('RGB', (max(W * scale, int(need)), H * scale + top_bar), (70, 22, 16))
    d = ImageDraw.Draw(img)
    face = {}
    for u in range(u0, u1 + 1):
        for y in range(y0, y1 + 1):
            col = None
            for k in range(depth):
                st = cells.get(P(u, y, k))
                if st is None and y <= 0:
                    col = _mixc((215, 95, 22), (70, 22, 16), min(0.6, k * 0.06))
                    break
                if st and st != AIR:
                    top, side = pal.colors(st)
                    if k == 0:
                        col = side if is_full(st) else _mixc(side, (40, 30, 30), 0.25)
                        face[(u, y)] = is_full(st)
                    else:
                        col = _mixc(side, (22, 14, 16), min(0.82, 0.38 + k * 0.05))
                    break
            if col is None:
                inside = any(cells.get(P(u, y, k)) == AIR for k in range(depth))
                col = (38, 26, 28) if inside else (70, 22, 16)
            X, Y = SX(u) * scale, (y1 - y) * scale + top_bar
            d.rectangle((X, Y, X + scale - 1, Y + scale - 1), fill=col)
    # outline of the cut solid: dark edge where a cut solid cell meets an opening
    for (u, y), full in face.items():
        if not full:
            continue
        X, Y = SX(u) * scale, (y1 - y) * scale + top_bar
        for du, dy, line in ((1, 0, (X + scale - 1, Y, X + scale - 1, Y + scale - 1)), (-1, 0, (X, Y, X, Y + scale - 1)),
                             (0, 1, (X, Y, X + scale - 1, Y)), (0, -1, (X, Y + scale - 1, X + scale - 1, Y + scale - 1))):
            if not face.get((u + (-du if flip else du), y + dy), False):
                d.line(line, fill=(18, 12, 14), width=2)
    ly = (y1 - 0) * scale + top_bar
    d.line((0, ly, W * scale, ly), fill=(255, 150, 40), width=1)
    path = (info.get('routes') or {}).get('reward_main') or []
    pts = [((SX(p[2] if axis == 'x' else p[0]) + .5) * scale, (y1 - p[1] + .5) * scale + top_bar) for p in path
           if u0 <= (p[2] if axis == 'x' else p[0]) <= u1]
    if len(pts) > 1:
        d.line(pts, fill=(255, 60, 60), width=3)
    boxes = []
    for r in info['rooms']:
        rx0, rz0, rx1, rz1 = r['rect']
        on = (rx0 <= at <= rx1) if axis == 'x' else (rz0 <= at <= rz1)
        if not on or not r['cells']:
            continue
        lo, hi = (rz0, rz1) if axis == 'x' else (rx0, rx1)
        lo, hi = max(lo, u0), min(hi, u1)
        if lo > hi:
            continue
        X, Y = (SX((lo + hi) / 2) + .5) * scale, (y1 - r['floor_y'] - 3) * scale + top_bar
        for _ in range(6):
            bb = d.textbbox((X, Y), r['label_ko'], font=font, anchor='mm')
            if not any(not (bb[2] < b[0] or bb[0] > b[2] or bb[3] < b[1] or bb[1] > b[3]) for b in boxes):
                break
            Y -= 20
        boxes.append(d.textbbox((X, Y), r['label_ko'], font=font, anchor='mm'))
        _label(d, (X, Y), r['label_ko'], font, fill=(255, 235, 200), bg=(0, 0, 0))
    d.rectangle((0, 0, img.width, top_bar - 2), fill=(10, 8, 10))
    d.text((6, 5), head1, font=font, fill=(255, 235, 210))
    d.text((6, 27), head2, font=font, fill=(220, 210, 190))
    Path(out_png).parent.mkdir(parents=True, exist_ok=True)
    img.save(out_png, optimize=True)
    return out_png
