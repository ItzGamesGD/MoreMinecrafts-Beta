#!/usr/bin/env python3
"""Build the EYES index (matrix id -> screenshot file) and one contact sheet from a ReleaseEyesClientCapture run.

Usage: eyes_index.py <client.log> <screenshot dir> <out dir>
Writes <out>/index.tsv, <out>/index.md and <out>/contact-sheet.png. It only arranges files; it judges nothing.
"""
import os
import re
import sys

log, shots, out = sys.argv[1], sys.argv[2], sys.argv[3]
rows = []
for line in open(log, encoding="utf-8", errors="replace"):
    m = re.search(r"RELEASE_EYES_SHOT (\S+) (\S+\.png)", line)
    if m:
        rows.append((m.group(1), m.group(2), os.path.isfile(os.path.join(shots, m.group(2)))))
os.makedirs(out, exist_ok=True)
with open(os.path.join(out, "index.tsv"), "w", encoding="utf-8") as f:
    f.write("matrix_id\tfile\tpresent\n")
    for r in rows:
        f.write(f"{r[0]}\t{r[1]}\t{'yes' if r[2] else 'no'}\n")
with open(os.path.join(out, "index.md"), "w", encoding="utf-8") as f:
    f.write("| # | matrix id | file |\n|---|---|---|\n")
    for i, r in enumerate(rows, 1):
        f.write(f"| {i} | {r[0]} | `{r[1]}`{'' if r[2] else ' (missing)'} |\n")
missing = sum(1 for r in rows if not r[2])
print(f"logged shots: {len(rows)}, missing files: {missing}")
try:
    from PIL import Image, ImageDraw
except ImportError:
    print("PIL missing: no contact sheet")
    sys.exit(0)
present = [r for r in rows if r[2]]
if not present:
    sys.exit("no screenshot found for any logged RELEASE_EYES_SHOT")
tw, th, cols, label = 480, 270, 4, 22
sheet = Image.new("RGB", (cols * tw, ((len(present) + cols - 1) // cols) * (th + label)), (24, 24, 24))
draw = ImageDraw.Draw(sheet)
for i, (mid, name, _) in enumerate(present):
    img = Image.open(os.path.join(shots, name)).convert("RGB")
    img.thumbnail((tw, th))
    x, y = (i % cols) * tw, (i // cols) * (th + label)
    sheet.paste(img, (x, y + label))
    draw.text((x + 4, y + 4), f"{i + 1}. {mid} {name[len('release-eyes-'):-4][:52]}", fill=(255, 255, 255))
sheet.save(os.path.join(out, "contact-sheet.png"))
print(f"contact sheet: {len(present)} shots")
