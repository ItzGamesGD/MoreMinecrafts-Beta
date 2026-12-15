#!/usr/bin/env python3
"""Aggregate ST-05 natural generation region records. Usage: aggregate.py <build/st05-natural-sampling>
Counts decisions per status per seed from the persisted records (DEC lines: '<id> <STATUS> <reason>', RES lines: reservations).
Records written by the driver are digest-checked by the mod itself; this script only reads them and reports UNKNOWN for anything it cannot parse."""
import collections, pathlib, sys

def main(root):
    root = pathlib.Path(root)
    total = collections.Counter()
    print("seed regions chambers reserved blocked other statuses")
    for sd in sorted(p for p in root.iterdir() if p.is_dir() and (p / "records").is_dir()):
        st = collections.Counter(); regions = 0; res = 0; unparsed = 0
        for f in sorted((sd / "records").glob("r_*.txt")):
            regions += 1
            lines = f.read_text(encoding="utf-8").splitlines()
            if not lines or not lines[-1].startswith("END "):
                unparsed += 1; continue
            for l in lines:
                if l.startswith("DEC "):
                    parts = l.split(" ")
                    st[parts[2] if len(parts) > 2 else "UNKNOWN"] += 1
                elif l.startswith("RES "):
                    res += 1
        n = sum(st.values())
        print(f"{sd.name} {regions} {n} {res} {st.get('BLOCKED_BY_UNRESOLVED', 0)} {dict(st)}" + (f" UNPARSED={unparsed}" if unparsed else ""))
        total.update(st); total["_reserved"] += res; total["_regions"] += regions
    print("TOTAL", dict(total))

if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "build/st05-natural-sampling")
