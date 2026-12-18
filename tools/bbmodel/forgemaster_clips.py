"""Piglin Forgemaster combat/locomotion clips (rework 2026-12-19), authored with anim_curves.

Clip LENGTHS and `hit` times are server-locked (PiglinForgemaster.Skill: ticks / 20, hit / 20) and must not change; the
timing test (PiglinForgemasterClipTimingTest) and anim_metrics N8 enforce that. Inside a clip the time budget is free.

Reading guide (rules from the rework brief, applied per clip):
  * anticipation: a small counter-move / crouch before the big move, and the axe dips a little before it is raised;
  * wind-up eases in, reaches the telegraph pose at or BEFORE the old time, then hangs for a beat;
  * strike accelerates (ease-in) so the contact frame is the fastest; contact stops hard, the arm drifts a few degrees
    past the strike pose and settles back, the rest of the body follows;
  * force travels pelvis -> torso -> shoulder -> elbow (each end time a few frames after its parent), head later than the
    torso, loincloth latest and widest;
  * held poses keep breathing / trembling; recovery passes through a combat stance, ends at the idle mean pose.
"""
from anim_curves import bake, breathe, bump, curve, overshoot, tremor, const, is_flat

PELVIS, TORSO, HEAD = "pelvis_bone", "torso_bone", "head_bone"
UR, LR, UL, LL = "arm_upper_right_bone", "arm_lower_right_bone", "arm_upper_left_bone", "arm_lower_left_bone"
LEG_UR, LEG_UL = "leg_upper_right_bone", "leg_upper_left_bone"
LEG_LR, LEG_LL = "leg_lower_right_bone", "leg_lower_left_bone"
LOIN_F, LOIN_B = "loin_front_bone", "loin_back_bone"
DOOR = "core_door_bone"
START_HOLD = 0.10  # N2: nothing may move faster than 15 deg/s in the first 0.1 s


def S(*frames, ease="inout"):
    """curve() that holds the first value for START_HOLD seconds."""
    f = list(frames)
    if len(f) > 1 and f[0][0] == 0 and f[1][0] > START_HOLD + 0.05:
        f.insert(1, (START_HOLD,) + tuple(f[0][1:4]) + ("linear",))
    return curve(*f, ease=ease)


def finish(length, bones, axe=None, axe_pitch=None, loop="once", hit=None, tele=None, impact=None, contact=None):
    out = {}
    for bone, chans in bones.items():
        d = {}
        for name, tr in chans.items():
            frames = bake(tr, length)
            if not is_flat(frames):
                d[name] = frames
        if d:
            out[bone] = d
    if axe is not None:
        dense = bake(curve(*[(f[0], f[1], 0, 0) + tuple(f[2:]) for f in axe]), length)
        axe_pitch(out, [(t, v[0]) for t, v in dense])
    markers = {}
    if hit is not None:
        markers["hit"] = hit
    if tele is not None:
        markers["telegraph"] = tele
    if impact is not None:
        markers["impact"] = impact
    if contact is not None:
        markers["contact"] = contact
    return (length, loop, out, markers)


PW = 0.679  # position (0..1) of the fastest point of the "whip" ease


def WE(start, peak):
    """End time of a whip segment that starts at `start` and moves fastest at `peak`."""
    return round(start + (peak - start) / PW, 3)


# peak-speed offset (s) of each bone relative to the contact, proximal first (N3: 2-6 frames per link)
LAG = {PELVIS: -0.12, TORSO: -0.06, UR: 0.0, LR: 0.05, UL: -0.03, LL: 0.02, HEAD: -0.01,
       LEG_UR: -0.08, LEG_UL: -0.08, LEG_LR: -0.06, LEG_LL: -0.06, LOIN_F: -0.07, LOIN_B: -0.07, DOOR: 0.0}
# end-time offsets for slow, symmetric (cosine) moves: the fastest point is mid-segment, so peaks lag by half of this
CHAIN_END = {PELVIS: 0.0, TORSO: 0.12, UR: 0.24, LR: 0.36, UL: 0.24, LL: 0.36, HEAD: 0.24, LEG_UR: 0.06, LEG_UL: 0.06,
             LEG_LR: 0.10, LEG_LL: 0.10, LOIN_F: 0.12, LOIN_B: 0.14, DOOR: 0.0}


def D(*frames):
    """desired axe pitch curve (deg, 0 upright, -90 level forward); frames are (t, deg[, ease])."""
    return frames


def v3(a):
    return tuple(a) if a is not None else (0, 0, 0)


def heavy(L, contact, tele, rec0, rec1, spec, axe, hit, impact, dl=0.38, ol=0.30):
    """A chop / slash: slow wind-up (cosine) to the telegraph pose, accelerating strike whose fastest point is the contact,
    hard stop + overshoot for the arm, whip-braked follow-through for the heavy parts, hold, recovery.
    spec[bone] = {"w": wind-up rotation, "h": strike rotation, "pw"/"ph": position poses, "over": overshoot, "dip": counter-move}."""
    bones = {}
    for bone, p in spec.items():
        lag = p.get("lag", LAG[bone])
        chans = {}
        for ch, wk, hk in (("rotation", "w", "h"), ("position", "pw", "ph")):
            if hk not in p and wk not in p:
                continue
            w, h = v3(p.get(wk)), v3(p.get(hk))
            if bone == UR:
                frames = [(0, 0, 0, 0), (tele,) + w, (contact,) + h + ("in25",), (rec0,) + h + ("linear",), (rec1, 0, 0, 0)]
            elif bone in (LR, LL):  # forearm snaps just after the shoulder
                frames = [(0, 0, 0, 0), (tele,) + w, (contact - 0.02,) + w + ("linear",), (contact + 0.12,) + h, (rec0,) + h + ("linear",), (rec1, 0, 0, 0)]
            else:
                end = WE(tele, contact + lag)
                frames = [(0, 0, 0, 0), (tele,) + w, (end,) + h + ("whip",), (max(rec0, end + 0.02),) + h + ("linear",), (rec1,) + (0, 0, 0)]
            tr = S(*frames)
            if ch == "rotation":
                if p.get("dip"):
                    tr = tr + bump(0.10, 0.10 + dl, p["dip"])
                if p.get("over"):
                    pk = contact + lag
                    tr = tr + bump(pk, pk + ol, p["over"])
            else:
                if p.get("pdip"):
                    tr = tr + bump(0.10, 0.10 + dl, p["pdip"])
            chans[ch] = tr
        bones[bone] = chans
    return bones


def static_pose(L, T, R0, R1, spec, off=CHAIN_END):
    """Reach a held pose by T (+ per-bone chain offset), hold, recover between R0 and R1 (+ offset)."""
    bones = {}
    for bone, p in spec.items():
        o = off.get(bone, 0.0)
        chans = {}
        for ch, key in (("rotation", "r"), ("position", "p")):
            if key not in p:
                continue
            pose = v3(p[key])
            chans[ch] = S((0, 0, 0, 0), (T + o,) + pose, (R0 + o,) + pose + ("linear",), (R1 + o, 0, 0, 0))
        bones[bone] = chans
    return bones


def clips(axe_pitch):
    c = {}
    fin = lambda *a, **k: finish(*a, axe_pitch=axe_pitch, **k)

    def micro(b, bone, amp, period, t0, t1, phase=0.0, axes=(1, 0, 0)):
        b[bone]["rotation"] = breathe(b[bone]["rotation"], amp, period, t0, t1, phase=phase, axes=axes)

    # ---- attack_overhead (1.3 s, hit 0.75): the axe is cocked over the head, chops down, bounces a few degrees, rests
    ao = heavy(1.3, 0.75, 0.48, 0.97, 1.2, {
        PELVIS: {"w": (0, -5, 0), "h": (0, 4, 0), "pw": (0, 1.2, 1.2), "ph": (0, -2.5, -2), "pdip": (0, -0.9, 0.6)},
        TORSO: {"w": (13, 0, 0), "h": (-30, 0, 0), "over": (-3, 0, 0), "dip": (-4, 0, 0)},
        UR: {"w": (155, 0, -8), "h": (45, 0, -4), "over": (-8, 0, 0), "dip": (-5, 0, 0)},
        LR: {"w": (28, 0, 0), "h": (0, 0, 0)},
        UL: {"w": (120, 0, 10), "h": (35, 0, 6)},
        LL: {"w": (20, 0, 0), "h": (8, 0, 0)},
        HEAD: {"w": (15, 0, 0), "h": (-16, 0, 0), "over": (4, 0, 0), "dip": (3, 0, 0), "lag": 0.01},
        LEG_UR: {"w": (6, 0, 0), "h": (22, 0, 0)}, LEG_UL: {"w": (-3, 0, 0), "h": (-10, 0, 0)},
        LOIN_F: {"w": (-10, 0, 0), "h": (22, 0, 0), "over": (9, 0, 0)}, LOIN_B: {"w": (8, 0, 0), "h": (-18, 0, 0), "over": (-8, 0, 0)},
    }, None, 0.75, 0.75, ol=0.26)
    micro(ao, TORSO, 0.7, 0.5, 0.80, 1.2)
    micro(ao, HEAD, 0.6, 0.5, 0.80, 1.2, 1.0)
    c["attack_overhead"] = fin(1.3, ao, axe=D((0, -30), (0.10, -30), (0.48, 58), (0.75, -90, "in25"), (0.97, -90), (1.2, -30), (1.3, -30)),
                               hit=0.75, tele=0.48, impact=[0.75])

    # ---- attack_cleave (1.1 s, hit 0.6): body winds to the right, short diagonal chop to the left
    ac = heavy(1.1, 0.60, 0.40, 0.80, 1.0, {
        PELVIS: {"w": (0, -6, 0), "h": (0, 8, 0), "pw": (0, 0, 0), "ph": (0, -1.2, -0.8), "pdip": (0, 0.6, 0.3)},
        TORSO: {"w": (6, -30, 0), "h": (-16, 34, 0), "over": (-2, 5, 0), "dip": (-3, 4, 0)},
        UR: {"w": (112, 0, 28), "h": (40, 0, -8), "over": (-5, 0, 0), "dip": (-4, 0, 0)},
        LR: {"w": (22, 0, 0), "h": (0, 0, 0), "over": (5, 0, 0)},
        UL: {"w": (30, 0, -24), "h": (20, 0, -10)},
        HEAD: {"w": (0, 24, 0), "h": (0, -34, 0), "over": (0, -4, 0)},
        LEG_UR: {"w": (0, 0, 0), "h": (16, 0, 0)},
        LOIN_F: {"w": (-8, 0, 0), "h": (20, 0, 0), "over": (8, 0, 0)},
    }, None, 0.6, 0.6, dl=0.28, ol=0.22)
    micro(ac, TORSO, 0.6, 0.4, 0.74, 1.0)
    c["attack_cleave"] = fin(1.1, ac, axe=D((0, -30), (0.10, -30), (0.40, 40), (0.60, -90, "in25"), (0.80, -90), (1.0, -30), (1.1, -30)),
                             hit=0.6, tele=0.40, impact=[0.6])

    # ---- skill_slash (2.5 s, hit 1.4): big wind-up to the back right, diagonal fan slash high-right -> low-left
    ss = heavy(2.5, 1.40, 1.12, 1.66, 2.4, {
        PELVIS: {"w": (0, -18, 0), "h": (0, 22, 0), "pw": (0, -1.5, 0), "ph": (0, -3, -2), "pdip": (0, 1.0, 0.6)},
        TORSO: {"w": (8, -62, 0), "h": (-26, 70, 0), "over": (-3, 6, 0), "dip": (-4, 3, 0)},
        UR: {"w": (145, 0, 34), "h": (50, 0, -22), "over": (-7, 0, 0), "dip": (-7, 0, 0)},
        LR: {"w": (26, 0, 0), "h": (0, 0, 0), "over": (6, 0, 0)},
        UL: {"w": (40, 0, -30), "h": (18, 0, -12)},
        HEAD: {"w": (0, 30, 0), "h": (0, -44, 0), "over": (0, -5, 0)},
        LEG_UR: {"w": (0, 0, 0), "h": (28, 0, 0)}, LEG_UL: {"w": (-14, 0, 0), "h": (-22, 0, 0)},
        LOIN_F: {"w": (-10, 0, 0), "h": (24, 0, 0), "over": (10, 0, 0)}, LOIN_B: {"w": (8, 0, 0), "h": (-20, 0, 0), "over": (-9, 0, 0)},
    }, None, 1.40, 1.40)
    micro(ss, TORSO, 0.7, 0.6, 1.66, 2.4)
    micro(ss, HEAD, 0.5, 0.6, 1.66, 2.4, 1.0)
    c["skill_slash"] = fin(2.5, ss, axe=D((0, -30), (0.10, -30), (1.12, 50), (1.40, -90, "in25"), (1.66, -90), (2.4, -30), (2.5, -30)),
                           hit=1.4, tele=1.12, impact=[1.4])

    # ---- skill_quake (3.3 s, hit 2.6): axe over the head, slammed into the floor at 1.4, held while the fissure
    # telegraphs (the planted body trembles), fire pillars at 2.6, axe wrenched out
    qk = heavy(3.3, 1.40, 1.15, 2.6, 3.2, {
        PELVIS: {"w": (0, -6, 0), "h": (0, 3, 0), "pw": (0, 1.5, 1), "ph": (0, -4, -3), "pdip": (0, 1.0, 0.8)},
        TORSO: {"w": (14, 0, 0), "h": (-38, 0, 0), "over": (-3, 0, 0), "dip": (-4, 0, 0)},
        UR: {"w": (165, 0, -6), "h": (58, 0, -2), "over": (-7, 0, 0), "dip": (-7, 0, 0)},
        LR: {"w": (28, 0, 0), "h": (0, 0, 0), "over": (6, 0, 0)},
        UL: {"w": (140, 0, 12), "h": (48, 0, 6)},
        HEAD: {"w": (18, 0, 0), "h": (-24, 0, 0), "over": (3, 0, 0)},
        LEG_UR: {"w": (0, 0, 0), "h": (26, 0, 8)}, LEG_UL: {"w": (0, 0, 0), "h": (-14, 0, -8)},
        LOIN_F: {"w": (-10, 0, 0), "h": (24, 0, 0), "over": (10, 0, 0)}, LOIN_B: {"w": (8, 0, 0), "h": (-20, 0, 0), "over": (-9, 0, 0)},
    }, None, 2.6, 2.6)
    qk[TORSO]["position"] = tremor(const(), 0.35, 5.0, 1.5, 2.6, axes=(0, 0, 1))
    micro(qk, TORSO, 0.9, 0.55, 1.5, 2.6)
    micro(qk, HEAD, 0.7, 0.55, 1.5, 2.6, 0.9)
    micro(qk, TORSO, 0.5, 0.5, 2.7, 3.2)
    c["skill_quake"] = fin(3.3, qk, axe=D((0, -30), (0.10, -30), (1.15, 62), (1.40, -90, "in25"), (2.6, -90), (3.2, -30), (3.3, -30)),
                           hit=2.6, tele=1.15, impact=[1.4, 2.6], contact=1.4)

    # ---- leap_slam (2.4 s, hit 1.6): crouch, leap, overhead chop on landing. Not in the authority doc (extra skill).
    lp = heavy(2.4, 1.60, 1.10, 1.88, 2.3, {
        PELVIS: {"w": (0, -4, 0), "h": (0, 4, 0)},
        TORSO: {"w": (14, 0, 0), "h": (-34, 0, 0), "over": (-3, 0, 0), "dip": (-5, 0, 0), "lag": -0.12},
        UR: {"w": (170, 0, -8), "h": (48, 0, -4), "over": (-7, 0, 0), "dip": (-6, 0, 0)},
        LR: {"w": (26, 0, 0), "h": (0, 0, 0)},
        UL: {"w": (140, 0, 12), "h": (40, 0, 6)},
        HEAD: {"w": (12, 0, 0), "h": (-20, 0, 0), "over": (3, 0, 0), "lag": -0.03},
        LOIN_F: {"w": (-10, 0, 0), "h": (24, 0, 0), "over": (10, 0, 0)}, LOIN_B: {"w": (8, 0, 0), "h": (-20, 0, 0), "over": (-9, 0, 0)},
    }, None, 1.6, 1.6, dl=0.45)
    lp[PELVIS]["position"] = S((0, 0, 0, 0), (0.50, 0, -5, 0), (1.12, 0, 34, -4, "out"), (1.50, 0, 0, 0, "in25"), (1.70, 0, -3, -2, "out"),
                               (1.88, 0, -3, -2, "linear"), (2.30, 0, 0, 0))
    lp[LEG_UR] = {"rotation": S((0, 0, 0, 0), (0.50, 36, 0, 0), (1.0, 40, 0, 0), (1.50, 14, 0, 0, "in"), (1.88, 14, 0, 0, "linear"), (2.3, 0, 0, 0))}
    lp[LEG_UL] = {"rotation": S((0, 0, 0, 0), (0.50, 30, 0, 0), (1.0, 56, 0, 0), (1.50, 8, 0, 0, "in"), (1.88, 8, 0, 0, "linear"), (2.3, 0, 0, 0))}
    lp[LEG_LR] = {"rotation": S((0, 0, 0, 0), (0.50, -44, 0, 0), (1.0, -70, 0, 0), (1.50, -10, 0, 0, "in"), (1.88, -10, 0, 0, "linear"), (2.3, 0, 0, 0))}
    lp[LEG_LL] = {"rotation": S((0, 0, 0, 0), (0.50, -40, 0, 0), (1.0, -84, 0, 0), (1.50, -10, 0, 0, "in"), (1.88, -10, 0, 0, "linear"), (2.3, 0, 0, 0))}
    micro(lp, TORSO, 0.6, 0.5, 1.9, 2.3)
    c["leap_slam"] = fin(2.4, lp, axe=D((0, -30), (0.10, -30), (0.50, -10), (1.0, 58), (1.10, 62), (1.60, -90, "in25"), (1.88, -90), (2.3, -30), (2.4, -30)),
                         hit=1.6, tele=1.10, impact=[1.5, 1.6], contact=1.6)

    # ---- skill_furnace (4.0 s, hit 1.0 = flame start): axe planted upright, core door opens, 2 s of flame, door shuts
    fu = static_pose(4.0, 0.80, 3.0, 3.5, {
        PELVIS: {"p": (0, -3, -2)},
        TORSO: {"r": (-10, 0, 0)}, HEAD: {"r": (26, 0, 0)},
        UR: {"r": (52, 0, -6)}, LR: {"r": (10, 0, 0)}, UL: {"r": (18, 0, -40)},
        LEG_UR: {"r": (8, 0, 10)}, LEG_UL: {"r": (8, 0, -10)},
    })
    fu[DOOR] = {"rotation": S((0, 0, 0, 0), (0.70, 0, 0, 0, "linear"), (1.0, 0, -105, 0), (3.0, 0, -105, 0, "linear"), (3.3, 0, 0, 0))}
    fu[TORSO]["position"] = tremor(const(), 0.3, 6.0, 1.0, 3.0, axes=(0, 0, 1))
    micro(fu, TORSO, 0.8, 0.45, 1.0, 3.0)
    micro(fu, HEAD, 0.6, 0.45, 1.0, 3.0, 1.2)
    micro(fu, TORSO, 0.5, 0.5, 3.5, 3.9)
    c["skill_furnace"] = fin(4.0, fu, axe=D((0, -30), (0.10, -30), (1.04, -172), (3.0, -172), (3.5, -30), (4.0, -30)), hit=1.0)

    # ---- overheat (3.0 s, takes effect at the end): axe thrust skyward, roar, shaking while the armour glows
    oh = static_pose(3.0, 0.55, 1.9, 2.5, {
        PELVIS: {"p": (0, -1.5, 0)},
        TORSO: {"r": (16, 0, 0)}, HEAD: {"r": (34, 0, 0)},
        UR: {"r": (160, 0, 16)}, LR: {"r": (16, 0, 0)}, UL: {"r": (40, 0, -78)}, LL: {"r": (24, 0, 0)},
        LEG_UR: {"r": (0, 0, 12)}, LEG_UL: {"r": (0, 0, -12)},
    })
    oh[TORSO]["position"] = tremor(const(), 0.4, 8.0, 0.55, 2.2, axes=(0, 0, 1))
    micro(oh, TORSO, 0.9, 0.4, 0.55, 2.2)
    micro(oh, HEAD, 0.7, 0.4, 0.55, 2.2, 1.0)
    c["overheat"] = fin(3.0, oh, axe=D((0, -30), (0.10, -30), (0.70, 8), (1.9, 8), (2.5, -30), (3.0, -30)), hit=3.0)

    # ---- stagger (2.5 s, vulnerable window ends at 2.5): hunched and rigid with the core door open
    sg = static_pose(2.5, 0.45, 1.8, 2.0, {
        PELVIS: {"p": (0, -4, 0)},
        TORSO: {"r": (-34, 0, 0)}, HEAD: {"r": (-22, 0, 0)},
        UR: {"r": (30, 0, 12)}, UL: {"r": (24, 0, -14)},
        LEG_UR: {"r": (28, 0, 8)}, LEG_UL: {"r": (20, 0, -8)}, LEG_LR: {"r": (-24, 0, 0)}, LEG_LL: {"r": (-18, 0, 0)},
    })
    sg[DOOR] = {"rotation": S((0, 0, 0, 0), (0.45, 0, -105, 0), (2.15, 0, -105, 0, "linear"), (2.4, 0, 0, 0))}
    sg[TORSO]["position"] = tremor(const(), 0.18, 6.0, 0.45, 1.95, axes=(0, 0, 1))
    micro(sg, TORSO, 0.8, 0.5, 0.45, 1.95)
    micro(sg, HEAD, 0.6, 0.5, 0.45, 1.95, 1.0)
    c["stagger"] = fin(2.5, sg, axe=D((0, -30), (0.10, -30), (0.50, -62), (1.8, -62), (2.2, -30), (2.5, -30)), hit=2.5)

    # ---- death (2.2 s, holds the last pose): stagger, core door pops, kneel, fall forward, bounce, rest
    def fall(kneel, final, off=0.0):
        k, f = v3(kneel), v3(final)
        sc = lambda a, m: tuple(x * m for x in a)
        return S((0, 0, 0, 0), (0.80 + off,) + k, (1.55,) + sc(f, 1.06) + ("in",), (1.75,) + sc(f, 0.97) + ("out",),
                 (2.05,) + f + ("inout",), (2.2,) + f + ("linear",))
    dt = {
        PELVIS: {"position": fall((0, -8, 0), (0, -14, -6)), "rotation": fall((0, 0, 0), (-40, 0, 0))},
        TORSO: {"rotation": fall((-22, 0, 0), (-48, 0, 0), 0.12)},
        HEAD: {"rotation": fall((-20, 0, 0), (-40, 0, 0), 0.24)},
        DOOR: {"rotation": S((0, 0, 0, 0), (0.30, 0, 0, 0, "linear"), (0.55, 0, -95, 0), (2.2, 0, -95, 0, "linear"))},
        LEG_UR: {"rotation": fall((78, 0, 0), (90, 0, 0), 0.06)}, LEG_UL: {"rotation": fall((72, 0, 0), (86, 0, 0), 0.06)},
        LEG_LR: {"rotation": fall((-88, 0, 0), (-92, 0, 0), 0.10)}, LEG_LL: {"rotation": fall((-84, 0, 0), (-92, 0, 0), 0.10)},
        UR: {"rotation": fall((30, 0, 18), (55, 0, 12), 0.24)}, UL: {"rotation": fall((20, 0, -18), (40, 0, -12), 0.24)},
        LR: {"rotation": S((0, 0, 0, 0), (1.55, 20, 0, 0, "in"), (1.75, 18, 0, 0, "out"), (2.05, 20, 0, 0), (2.2, 20, 0, 0, "linear"))},
        LOIN_F: {"rotation": S((0, 0, 0, 0), (0.9, 0, 0, 0, "linear"), (1.5, 30, 0, 0, "in"), (1.72, 46, 0, 0, "out"), (2.05, 40, 0, 0), (2.2, 40, 0, 0, "linear"))},
    }
    c["death"] = fin(2.2, dt, loop="hold", impact=[1.55])

    # ---- walk (1.4 s loop): heavy plod. Pelvis dips when a foot lands, torso counter-twist a beat later, arms and
    # loincloth later still. Sampled analytically (30 keys/s), no 8-point polygon.
    import math
    W = 1.4
    w = lambda t, d=0.0: 2 * math.pi * t / W - d
    from anim_curves import Track
    T = lambda fx, fy, fz: Track(lambda t: (fx(t), fy(t), fz(t)))
    z = lambda t: 0.0
    sm = lambda x: ((1 + x) / 2) ** 2  # smooth 0..1 bump of a sine
    wk = {
        PELVIS: {"position": T(z, lambda t: 0.45 * (1 + math.cos(2 * w(t))), z)},
        LEG_UR: {"rotation": T(lambda t: 28 * math.sin(w(t)), z, z)},
        LEG_UL: {"rotation": T(lambda t: -28 * math.sin(w(t)), z, z)},
        LEG_LR: {"rotation": T(lambda t: 4 + 30 * sm(math.sin(w(t, 1.2))), z, z)},
        LEG_LL: {"rotation": T(lambda t: -4 - 30 * sm(math.sin(w(t, 1.2 + math.pi))), z, z)},
        TORSO: {"rotation": T(lambda t: 6 + 1.5 * math.cos(w(t, 1.1 - 0.5 * math.pi)), lambda t: 6 * math.sin(w(t, 1.1)), z)},
        UR: {"rotation": T(lambda t: -14 * math.sin(w(t, 1.4)), z, lambda t: 8)},
        UL: {"rotation": T(lambda t: 18 * math.sin(w(t, 1.4)), z, lambda t: -6)},
        HEAD: {"rotation": T(z, lambda t: -4 * math.sin(w(t, 1.6)), z)},
        LOIN_F: {"rotation": T(lambda t: -6 * math.sin(w(t, 1.7 - 0.6)), z, z)},
        LOIN_B: {"rotation": T(lambda t: 6 * math.sin(w(t, 1.7 - 0.6)), z, z)},
    }
    c["walk"] = finish(W, wk, axe_pitch=axe_pitch, loop="loop")
    return c
