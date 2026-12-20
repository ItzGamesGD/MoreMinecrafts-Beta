#!/usr/bin/env python3
"""Offline "naturalness" metrics (N1-N9) for converted entity-model animations. No game needed.

    python3 tools/bbmodel/anim_metrics.py MODEL.json [--out DIR] [--enforce] [--clips a,b] [--java-skills FILE]

MODEL.json is an assets/moreminecrafts/entity_models/<id>.json written by convert_bbmodel.py --animations. Clips are
sampled at 60 Hz with the SAME interpolation the runtime uses (linear / catmullrom per key; the later key of a segment
decides, like vanilla). Every threshold below is PROVISIONAL (owner has not approved numbers) and lives in one table.

Exit status is 1 when --enforce is given and a clip of an enforced model fails. Clips listed in WAIVERS are reported but
do not fail the run; each waiver carries its reason, which the PR text repeats.
"""
import argparse
import json
import math
import re
import sys
from pathlib import Path

HZ = 60
C = {  # PROVISIONAL thresholds
    "N1_MAX_DV": 140.0, "N1_DERIVED_X": 2.0,  # derived bones (axe_hold_bone sums up to four joints) get N1_DERIVED_X * limit         # deg/s change of angular velocity between adjacent 60 Hz samples, per bone and axis
    "N1_IMPACT_FRAMES": 2,      # +- frames around an `impact` marker are exempt
    "N2_EDGE_S": 0.10, "N2_MAX_V": 15.0,
    "N3_MIN_F": 2, "N3_MAX_F": 6, "N3_MIN_RANGE": 6.0,
    "N4_MIN_WINDUP_S": 0.12, "N4_RATIO": 1.2,
    "N5_PCT": (0.03, 0.10), "N5_DEG": (3.0, 12.0), "N5_RETURN_S": (0.15, 0.35),
    "N6_STILL_S": 0.20, "N6_STILL_EPS": 0.05, "N6_HOLD_S": 0.5, "N6_HOLD_MICRO": (0.4, 1e9),
    "N7_MIN_POINTS": 24,
    "N8_EPS_S": 0.001,
    "N9_MAX_DEG": 8.0,
}

# swing bone per clip (rotation X) for N4/N5; chains per clip kind for N3
MAIN_BONE = "arm_upper_right_bone"
DERIVED = ("axe_hold_bone", "trident_hold_bone")
STRIKE_CLIPS = ("attack_overhead", "attack_cleave", "skill_slash", "skill_quake", "leap_slam")
CHAINS = [("pelvis_bone", "torso_bone"), ("torso_bone", "arm_upper_right_bone"), ("arm_upper_right_bone", "arm_lower_right_bone"),
          ("torso_bone", "head_bone"), ("pelvis_bone", "loin_front_bone")]
# telegraph (peak wind-up) times of the pre-rework data: the new peak must be at the same time or earlier (N8)
ORIGINAL_TELEGRAPH = {"attack_overhead": 0.5, "attack_cleave": 0.45, "skill_slash": 1.2, "skill_quake": 1.2, "leap_slam": 1.15}
# clip -> {check: reason}; reported as WAIVED, not failed
WAIVERS = {}


# ------------------------------------------------------------------ sampling
def _catmull(d, p0, p1, p2, p3):
    return 0.5 * (2 * p1 + (p2 - p0) * d + (2 * p0 - 5 * p1 + 4 * p2 - p3) * d * d + (3 * p1 - p0 - 3 * p2 + p3) * d ** 3)


def sample_channel(keys, t):
    """keys: [[time, [x,y,z], interp?]...] sorted. Returns [x,y,z] at t (holds the ends)."""
    if t <= keys[0][0]:
        return list(keys[0][1])
    if t >= keys[-1][0]:
        return list(keys[-1][1])
    lo, hi = 0, len(keys) - 1
    while hi - lo > 1:
        mid = (lo + hi) // 2
        if keys[mid][0] <= t:
            lo = mid
        else:
            hi = mid
    a, b = keys[lo], keys[hi]
    d = (t - a[0]) / (b[0] - a[0]) if b[0] > a[0] else 0.0
    mode = b[2] if len(b) > 2 else "linear"
    if mode == "step":
        return list(a[1])
    if mode == "catmullrom":
        p0 = keys[max(0, lo - 1)][1]
        p3 = keys[min(len(keys) - 1, hi + 1)][1]
        return [_catmull(d, p0[i], a[1][i], b[1][i], p3[i]) for i in range(3)]
    return [a[1][i] + (b[1][i] - a[1][i]) * d for i in range(3)]


class Clip:
    def __init__(self, name, data):
        self.name = name
        self.length = float(data["length"])
        self.loop = data.get("loop", "once")
        self.bones = data["bones"]
        self.markers = data.get("markers", {})
        self.n = int(round(self.length * HZ)) + 1
        self.times = [i / HZ for i in range(self.n)]
        self._cache = {}

    def series(self, bone, channel="rotation"):
        """-> list of [x,y,z] per frame (zeros when the bone/channel has no keys)."""
        k = (bone, channel)
        if k not in self._cache:
            keys = self.bones.get(bone, {}).get(channel)
            if not keys:
                self._cache[k] = [[0.0, 0.0, 0.0] for _ in self.times]
            else:
                self._cache[k] = [sample_channel(keys, t) for t in self.times]
        return self._cache[k]

    def hit(self):
        h = self.markers.get("hit")
        return None if h is None else float(h)

    def contact(self):
        """Moment the main swing bone meets its target: explicit `contact` marker, else the first impact, else hit."""
        if "contact" in self.markers:
            return float(self.markers["contact"])
        i = self.impacts()
        return i[0] if i else self.hit()

    def impacts(self):
        v = self.markers.get("impact", [])
        return [float(x) for x in (v if isinstance(v, list) else [v])]


def vel(series):
    return [[(series[i + 1][a] - series[i][a]) * HZ for a in range(3)] for i in range(len(series) - 1)]


def norm(v):
    return math.sqrt(sum(c * c for c in v))


# ------------------------------------------------------------------ checks (each returns (ok, detail))
def n1(clip):
    ex = set()
    for t in clip.impacts():
        f = int(round(t * HZ))
        ex.update(range(f - C["N1_IMPACT_FRAMES"] - 1, f + C["N1_IMPACT_FRAMES"] + 2))
    worst = (0.0, None)
    for bone in clip.bones:
        k = C["N1_DERIVED_X"] if bone in DERIVED else 1.0
        s = clip.series(bone, "rotation")
        if clip.loop == "loop":
            s = s + [s[1]]  # close the seam: frame n-1 == frame 0, then step into frame 1
        v = vel(s)
        for i in range(len(v) - 1):
            if i in ex:
                continue
            for a in range(3):
                dv = abs(v[i + 1][a] - v[i][a]) / k  # normalised so one threshold covers both
                if dv > worst[0]:
                    worst = (dv, (bone, "xyz"[a], round(clip.times[min(i + 1, clip.n - 1)], 3)))
    return worst[0] <= C["N1_MAX_DV"], {"max_dv": round(worst[0], 1), "at": worst[1]}


def n2(clip):
    if clip.loop == "loop":
        return True, {"note": "loop (seam covered by N1)"}
    edge = int(round(C["N2_EDGE_S"] * HZ))
    worst = (0.0, None)
    for bone in clip.bones:
        v = vel(clip.series(bone, "rotation"))
        for lo, hi in ((0, edge), (len(v) - edge, len(v))):
            for i in range(max(0, lo), min(len(v), hi)):
                m = max(abs(c) for c in v[i])
                if m > worst[0]:
                    worst = (m, (bone, round(clip.times[i], 3)))
    return worst[0] <= C["N2_MAX_V"], {"max_v": round(worst[0], 1), "at": worst[1]}


def _speed(clip, bone):
    r = [norm(v) for v in vel(clip.series(bone, "rotation"))]
    if bone == "pelvis_bone":  # the pelvis mostly moves by position: 1 px ~ 5 deg
        p = [norm(v) * 5.0 for v in vel(clip.series(bone, "position"))]
        r = [a + b for a, b in zip(r, p)]
    return r


def _peak_time(speed, lo, hi):
    best, bi = -1.0, None
    for i in range(max(0, lo), min(len(speed), hi + 1)):
        if speed[i] > best:
            best, bi = speed[i], i
    return bi, best


def _range(series, lo, hi):
    seg = series[lo:hi + 1]
    return max(max(s[a] for s in seg) - min(s[a] for s in seg) for a in range(3))


def n3(clip):
    if clip.loop == "loop":
        win = (0, clip.n - 1)
    elif clip.hit() is not None or "contact" in clip.markers:
        win = (max(0, int((clip.contact() - 0.35) * HZ)), min(clip.n - 1, int((clip.contact() + 0.05) * HZ)))
    else:
        win = (0, min(clip.n - 1, int(0.8 * HZ)))
    res, bad = [], []
    for p, c in CHAINS:
        if p not in clip.bones or c not in clip.bones:
            continue
        rp = max(_range(clip.series(p, "rotation"), *win), _range(clip.series(p, "position"), *win) * 5)
        rc = _range(clip.series(c, "rotation"), *win)
        if rp < C["N3_MIN_RANGE"] or rc < C["N3_MIN_RANGE"]:
            continue
        ip, _ = _peak_time(_speed(clip, p), *win)
        ic, _ = _peak_time(_speed(clip, c), *win)
        lag = ic - ip
        if clip.loop == "loop":
            period = (clip.n - 1) / 2  # a plod repeats every half cycle (left/right), so peaks come twice per loop
            lag %= period
            if lag > period / 2:
                lag -= period
        res.append("%s->%s %+df" % (p.replace("_bone", ""), c.replace("_bone", ""), lag))
        if not (C["N3_MIN_F"] <= lag <= C["N3_MAX_F"]):
            bad.append(res[-1])
    return not bad, {"lags": res, "bad": bad}


def n4(clip):
    if clip.name not in STRIKE_CLIPS or clip.hit() is None:
        return True, {"note": "n/a"}
    s = [v[0] for v in clip.series(MAIN_BONE)]
    hf = int(round(clip.contact() * HZ))
    tp = max(range(hf + 1), key=lambda i: abs(s[i] - s[0]))
    sign = 1.0 if s[hf] >= s[tp] else -1.0  # strike direction
    v = [(s[i + 1] - s[i]) * HZ for i in range(len(s) - 1)]
    wind = [x for x in v[:tp]]
    run = best = 0
    for x in wind:
        run = run + 1 if x * sign < 0 else 0
        best = max(best, run)
    wind_peak = max((abs(x) for x in wind), default=0.0)
    strike_peak = max((abs(x) for x in v[tp:min(len(v), hf + 3)]), default=0.0)
    ok = best / HZ >= C["N4_MIN_WINDUP_S"] and strike_peak >= C["N4_RATIO"] * wind_peak
    return ok, {"windup_s": round(best / HZ, 2), "windup_peak": round(wind_peak), "strike_peak": round(strike_peak)}


def n5(clip):
    if clip.name not in STRIKE_CLIPS or clip.hit() is None:
        return True, {"note": "n/a"}
    s = [v[0] for v in clip.series(MAIN_BONE)]
    hf = int(round(clip.contact() * HZ))
    tp = max(range(hf + 1), key=lambda i: abs(s[i] - s[0]))
    sign = 1.0 if s[hf] >= s[tp] else -1.0
    amp = abs(s[tp] - s[hf])
    end = min(len(s) - 1, hf + int(0.35 * HZ))
    # overshoot = the FIRST local maximum of the excursion past the strike pose (later growth is the recovery pose)
    ex, ei = 0.0, hf
    for i in range(hf, end + 1):
        e = (s[i] - s[hf]) * sign
        if e > ex:
            ex, ei = e, i
        elif e < ex - 1.0:
            break
    ret = None
    for i in range(ei, len(s)):
        if (s[i] - s[hf]) * sign <= 0.5 * ex:  # back to half of the excursion
            ret = (i - hf) / HZ
            break
    pct_ok = C["N5_PCT"][0] * amp <= ex <= C["N5_PCT"][1] * amp
    deg_ok = C["N5_DEG"][0] <= ex <= C["N5_DEG"][1]
    ok = (pct_ok or deg_ok) and ret is not None and C["N5_RETURN_S"][0] <= ret <= C["N5_RETURN_S"][1]
    return ok, {"overshoot_deg": round(ex, 1), "amp": round(amp), "return_s": None if ret is None else round(ret, 2)}


def n6(clip):
    w = int(round(C["N6_STILL_S"] * HZ))
    every = {}
    for bone in clip.bones:
        for ch in ("rotation", "position"):
            if ch in clip.bones[bone]:
                every[(bone, ch)] = clip.series(bone, ch)
    last_ok = clip.n - 1 - (int(0.3 * HZ) if clip.loop == "hold" else 0)  # a hold clip ends in its final pose
    bad = None
    for i in range(0, last_ok - w + 1):
        if all(_range(s, i, i + w) < C["N6_STILL_EPS"] for s in every.values()):
            bad = round(i / HZ, 2)
            break
    still_arm = None
    hw = int(round(C["N6_HOLD_S"] * HZ))
    arm = clip.series(MAIN_BONE)
    for i in range(0, last_ok - hw + 1):
        if _range(arm, i, i + hw) < 1.5:
            micro = max(_range(clip.series(b), i, i + hw) for b in ("torso_bone", "head_bone"))
            if not (C["N6_HOLD_MICRO"][0] <= micro <= C["N6_HOLD_MICRO"][1]):
                still_arm = (round(i / HZ, 2), round(micro, 2))
                break
    return bad is None and still_arm is None, {"dead_still_at": bad, "held_without_micro": still_arm}


def n7(clip, raw):
    if clip.loop != "loop":
        return True, {"note": "n/a"}
    worst = None
    for bone, chans in raw.items():
        for ch, keys in chans.items():
            moving = len({tuple(round(c, 2) for c in k[1]) for k in keys}) > 2
            smooth = any(len(k) > 2 and k[2] == "catmullrom" for k in keys)
            if moving and not smooth and len(keys) - 1 < C["N7_MIN_POINTS"]:
                worst = (bone, ch, len(keys) - 1)
                break
        if worst:
            break
    return worst is None, {"coarse": worst}


def n8(clip, skills):
    if skills is None or clip.name not in skills:
        return True, {"note": "n/a (not a Skill clip)"}
    ticks, hit = skills[clip.name]
    d = {}
    ok = abs(clip.length - ticks / 20.0) <= C["N8_EPS_S"]
    d["length"] = (clip.length, ticks / 20.0)
    h = clip.hit()
    if clip.inferred or h is None or abs(h - hit / 20.0) > C["N8_EPS_S"]:
        ok = False
    d["hit"] = (h, hit / 20.0)
    if clip.name in ORIGINAL_TELEGRAPH:
        s = [v[0] for v in clip.series(MAIN_BONE)]
        hf = int(round((clip.contact() or 0) * HZ))
        tp = max(range(hf + 1), key=lambda i: abs(s[i] - s[0])) / HZ
        d["telegraph"] = (round(tp, 3), ORIGINAL_TELEGRAPH[clip.name])
        if tp > ORIGINAL_TELEGRAPH[clip.name] + 0.02:
            ok = False
    return ok, d


def idle_mean(idle):
    out = {}
    for bone in idle.bones:
        s = idle.series(bone)
        out[bone] = [sum(v[a] for v in s) / len(s) for a in range(3)]
    return out


def n9(clip, mean):
    if clip.loop == "loop" or mean is None:
        return True, {"note": "n/a"}
    worst = (0.0, None)
    for bone in set(clip.bones) | set(mean):
        s = clip.series(bone)
        m = mean.get(bone, [0, 0, 0])
        for label, v in (("start", s[0]), ("end", s[-1])):
            if clip.loop == "hold" and label == "end":
                continue  # death keeps its final pose
            for a in range(3):
                d = abs(v[a] - m[a])
                if d > worst[0]:
                    worst = (d, (bone, "xyz"[a], label))
    return worst[0] <= C["N9_MAX_DEG"], {"max_diff": round(worst[0], 1), "at": worst[1]}


# ------------------------------------------------------------------ driver
def java_skills(path):
    if not path or not Path(path).exists():
        return None
    text = Path(path).read_text(encoding="utf-8")
    return {m.group(1): (int(m.group(2)), int(m.group(3)))
            for m in re.finditer(r'\w+\(\d+, "(\w+)", (\d+), (\d+)\)', text)}


def analyse(model, skills):
    anims = model["animations"]
    clips = {n: Clip(n, d) for n, d in anims.items()}
    for n, c in clips.items():
        c.inferred = False
        if skills and n in skills and c.hit() is None:  # pre-rework data has no markers: measure at the server hit tick
            c.markers = dict(c.markers, hit=skills[n][1] / 20.0)
            c.inferred = True
    mean = idle_mean(clips["idle"]) if "idle" in clips else None
    rows = {}
    for name, clip in clips.items():
        raw = anims[name]["bones"]
        rows[name] = {
            "N1": n1(clip), "N2": n2(clip), "N3": n3(clip), "N4": n4(clip), "N5": n5(clip), "N6": n6(clip),
            "N7": n7(clip, raw), "N8": n8(clip, skills), "N9": n9(clip, mean),
        }
    return clips, rows


def keycount(model):
    return {n: sum(len(k) for b in d["bones"].values() for k in b.values()) for n, d in model["animations"].items()}


def render_table(model_id, model, rows):
    kc = keycount(model)
    lines = ["| clip | keys | " + " | ".join("N%d" % i for i in range(1, 10)) + " |", "|---|---|" + "---|" * 9]
    for name, r in rows.items():
        cells = []
        for i in range(1, 10):
            ok, d = r["N%d" % i]
            if "note" in d and ok:
                cells.append("–")
            else:
                cells.append("PASS" if ok else "**FAIL**")
        lines.append("| %s | %d | %s |" % (name, kc[name], " | ".join(cells)))
    lines.append("")
    for name, r in rows.items():
        for k, (ok, d) in r.items():
            if not ok:
                lines.append("- `%s` %s: %s" % (name, k, json.dumps(d, ensure_ascii=False)))
    return "\n".join(lines)


def plots(model_id, clips, out):
    try:
        import matplotlib
        matplotlib.use("Agg")
        import matplotlib.pyplot as plt
    except ImportError:
        return
    out.mkdir(parents=True, exist_ok=True)
    for name, clip in clips.items():
        fig, ax = plt.subplots(2, 1, figsize=(9, 5), sharex=True)
        for bone in (MAIN_BONE, "torso_bone", "pelvis_bone", "head_bone", "arm_lower_right_bone"):
            if bone in clip.bones:
                a = [v[0] for v in clip.series(bone)]
                ax[0].plot(clip.times, a, label=bone.replace("_bone", ""))
                ax[1].plot(clip.times[:-1], [(a[i + 1] - a[i]) * HZ for i in range(len(a) - 1)])
        for k, t in (("hit", clip.hit()),):
            if t is not None:
                for x in ax:
                    x.axvline(t, color="k", ls="--", lw=0.8)
        ax[0].set_ylabel("rotation X (deg)")
        ax[1].set_ylabel("deg/s")
        ax[1].set_xlabel("s")
        ax[0].legend(fontsize=6, ncol=3)
        ax[0].set_title("%s / %s" % (model_id, name))
        fig.tight_layout()
        fig.savefig(out / ("%s_%s.png" % (model_id, name)), dpi=90)
        plt.close(fig)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("model")
    ap.add_argument("--out")
    ap.add_argument("--enforce", action="store_true", help="exit 1 when a non-waived clip fails")
    ap.add_argument("--clips", help="comma list; default every clip")
    ap.add_argument("--java-skills", default=None)
    ap.add_argument("--json", help="write the full result as JSON")
    a = ap.parse_args()
    model = json.loads(Path(a.model).read_text(encoding="utf-8"))
    model_id = Path(a.model).stem
    skills = java_skills(a.java_skills)
    clips, rows = analyse(model, skills)
    if a.clips:
        keep = set(a.clips.split(","))
        clips = {k: v for k, v in clips.items() if k in keep}
        rows = {k: v for k, v in rows.items() if k in keep}
    print(render_table(model_id, model, rows))
    if a.json:
        Path(a.json).write_text(json.dumps({n: {k: {"ok": ok, **d} for k, (ok, d) in r.items()} for n, r in rows.items()},
                                           indent=1, default=str), encoding="utf-8")
    if a.out:
        plots(model_id, clips, Path(a.out))
    failed = [(n, k) for n, r in rows.items() for k, (ok, _) in r.items() if not ok and k not in WAIVERS.get(n, {})]
    if a.enforce and failed:
        print("\nFAILED:", failed, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
