#!/usr/bin/env python3
"""Aggregate ST-05 construction / restart / variant measurements. Usage: aggregate_build.py <build/st05-natural-sampling>
Reads, per seed directory: records/r_*.txt (RES lines), st05_B.log (construction lines), metrics.txt, restart.txt.
The variant of a reserved arena is a pure function of its id (ArenaDesign.variantOf); it is recomputed here for every reservation, built or not."""
import collections, pathlib, re, sys

M = (1 << 64) - 1

def mix(a, b):
    h = (a * 0x9E3779B97F4A7C15 + b) & M
    h ^= h >> 30; h = (h * 0xBF58476D1CE4E5B9) & M
    h ^= h >> 27; h = (h * 0x94D049BB133111EB) & M
    h ^= h >> 31
    return h

def variant_of(cid):
    v = mix(cid, 0x51ED) & 3          # Long.remainderUnsigned(.., 4)
    return "INTACT" if v <= 1 else "RUINED_PARTIAL_DOME" if v == 2 else "RUINED_NATURAL_CEILING"

CON = re.compile(r"construction id=(\w+) center=(-?\d+),(-?\d+) state_at_entry=(\w+) final_state=(\w+) verify_failures=(\[.*?\]|null) plan_mismatches=(\d+|null) ms=(\d+)")

def main(root):
    root = pathlib.Path(root)
    variants = collections.Counter(); built = collections.Counter(); finals = collections.Counter()
    by_phase = collections.Counter(); ms = []; mism = 0; fails = 0; reserved = 0; built_n = 0
    restart = collections.Counter(); rss = collections.defaultdict(list); secs = collections.defaultdict(list)
    for sd in sorted(p for p in root.iterdir() if p.is_dir() and (p / "records").is_dir()):
        ids = []
        for f in (sd / "records").glob("r_*.txt"):
            for l in f.read_text(encoding="utf-8").splitlines():
                if l.startswith("RES "):
                    ids.append(l.split(" ")[1])
        reserved += len(ids)
        for i in ids:
            variants[variant_of(int(i, 16))] += 1
        for name, phase in (("st05_A.log", "A"), ("st05_B.log", "B")):
            logf = sd / name
            if not logf.exists(): continue
            for l in logf.read_text(encoding="utf-8", errors="replace").splitlines():
                m = CON.search(l)
                if m:
                    built_n += 1; by_phase[phase] += 1; finals[m.group(5)] += 1; built[variant_of(int(m.group(1), 16))] += 1
                    ms.append(int(m.group(8))); mism += int(m.group(7)) if m.group(7).isdigit() else 0; fails += m.group(6) not in ("[]", "null")
        rf = sd / "restart.txt"
        if rf.exists():
            t = rf.read_text()
            for key in ("constructions_logged_after_restart=0", "regions_hash_equal=true", "construction_hash_equal=true",
                        "existing_records_changed=0", "reservations_lost_after_restart=0"):
                restart[key] += key in t
            m2 = re.search(r"reservations_added_after_restart=(\d+)", t); restart["reservations_added_total"] += int(m2.group(1)) if m2 else 0
            m3 = re.search(r"new_records_after_restart=(\d+)", t); restart["new_records_total"] += int(m3.group(1)) if m3 else 0
            restart["seeds_with_restart_check"] += 1 if t.strip() else 0
        mf = sd / "metrics.txt"
        if mf.exists():
            for l in mf.read_text().splitlines():
                d = dict(x.split("=", 1) for x in l.split() if "=" in x)
                if "phase" in d:
                    secs[d["phase"]].append(int(d.get("seconds", 0)))
                    if "max_rss_kb" in d: rss[d["phase"]].append(int(d["max_rss_kb"]))
    def stats(a):
        if not a: return "n/a"
        a = sorted(a); return f"n={len(a)} median={a[len(a)//2]} max={a[-1]}"
    print(f"reserved arenas: {reserved}")
    print("variant of ALL reservations (computed from ids):", dict(variants), {k: f"{v/max(reserved,1)*100:.0f}%" for k, v in variants.items()})
    print(f"constructions logged: {built_n} (phase A {by_phase['A']}, phase B {by_phase['B']})  final_state={dict(finals)}  variants_built={dict(built)}")
    print(f"verify_failures_nonempty={fails} plan_mismatches_total={mism}  construction ms: {stats(ms)}")
    print("restart check (phase C):", dict(restart))
    for ph in sorted(secs): print(f"phase {ph}: seconds {stats(secs[ph])}  max_rss_kb {stats(rss[ph])}")

if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "build/st05-natural-sampling")
