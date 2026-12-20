#!/usr/bin/env python3
"""Mark docs/LIVE_VALIDATION_BACKLOG.md with the 2026-12-20 matrix results (owner request of 2026-12-20).

Usage: apply_backlog.py   (run build_matrix.py first; reads the matrix .tsv, rewrites the backlog from main 306d6ae8)
Rules (prompt A7): AUTO PASS -> [x] with evidence; CLOSE -> [x] struck through with the superseding doc/line;
REWRITE -> original struck and kept, a current-design line under it carries its own result; every other result keeps
[ ] and gets its status and matrix id. Non-checkbox lines get the same status suffix. No original text is removed.
"""
import csv
import os
import re
import subprocess

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
PATH = 'docs/LIVE_VALIDATION_BACKLOG.md'
MATRIX = 'docs/validation/RELEASE_VALIDATION_MATRIX_2026-12-20'
DATE = '2026-12-20'

lines = subprocess.run(['git', '-C', ROOT, 'show', '306d6ae8:' + PATH], capture_output=True, text=True, check=True).stdout.split('\n')
rows = list(csv.DictReader(open(os.path.join(ROOT, MATRIX + '.tsv'), encoding='utf-8'), delimiter='\t'))


def tests(r):
    refs = [t.strip() for t in (r['new_test'] + ';' + r['existing_test']).split(';') if '#' in t]
    short = [os.path.basename(t).replace('.java', '') for t in refs]
    if not short:
        return ''
    return ', '.join(f'`{s}`' for s in short[:3]) + (f' 외 {len(short) - 3}건' if len(short) > 3 else '')


def evidence(r):
    t = tests(r)
    return (t + ', ' if t else '') + r['evidence']


def status(r):
    res = r['result']
    note = f' — {r["note"]}' if r['note'] else ''
    if res == 'PASS':
        return f'**AUTO PASS ({DATE})** — 증거: {evidence(r)} ({r["id"]})'
    if res == 'PARTIAL':
        return f'**AUTO PARTIAL ({DATE})** — 증거: {evidence(r)}{note} ({r["id"]})'
    if res == 'EYES':
        return f'**EYES ({DATE})** — 사람 확인 필요; 캡처: {r["evidence"]}{note} ({r["id"]})'
    if res == 'DECISION':
        return f'**DECISION ({DATE})** — 오너 결정 필요{note} ({r["id"]})'
    return f'**{res} ({DATE})**{note} ({r["id"]})'


OWNER_ADOPTED = '2026-12-20 소유자: 코드값을 정답으로 채택'
out = {}      # line index -> replacement text
after = {}    # line index -> extra lines inserted below
for r in rows:
    n = int(r['source_line'].rsplit(':', 1)[1]) - 1
    line = lines[n]
    m = re.match(r'^(\s*)- \[ \] (.*)$', line)
    if m:
        ind, text = m.groups()
        if r['class'] == 'CLOSE':
            out[n] = f'{ind}- [x] ~~{text}~~ **CLOSED — superseded** ({r["authority"]}) ({r["id"]})'
        elif r['class'] == 'REWRITE':
            out[n] = f'{ind}- [x] ~~{text}~~ **REWRITE ({DATE})** — 아래 현행 설계 줄로 검증 ({r["id"]})'
            box = 'x' if r['result'] == 'PASS' else ' '
            after[n] = [f'{ind}  - [{box}] 현행 설계: {r["current_design_line"]} — {status(r)}']
        elif r['result'] == 'PASS':
            out[n] = f'{ind}- [x] **AUTO PASS ({DATE})** {text} — 증거: {evidence(r)} ({r["id"]})'
        else:
            out[n] = f'{ind}- [ ] {text} — {status(r)}'
    elif line.lstrip().startswith('#### '):
        # ACT entries: keep the heading, add an automated-result line under it.
        after[n] = ['', f'- **자동 검증 ({DATE}):** {status(r)}']
    else:
        if r['class'] == 'REWRITE' and r['current_design_line'] and OWNER_ADOPTED in r['note']:
            # Owner decision 2026-12-20 (code value adopted): strike the outdated text, keep it, add the corrected line.
            m2 = re.match(r'^(\s*- )(.*)$', line)
            out[n] = f'{m2.group(1)}~~{m2.group(2)}~~ — **REWRITE ({DATE})** ({r["id"]})'
            after[n] = [f'  - 현행 설계: {r["current_design_line"]} — {status(r)}']
        elif r['class'] == 'REWRITE' and r['current_design_line']:
            out[n] = f'{line} — **REWRITE ({DATE})** ({r["id"]})'
            after[n] = [f'  - 현행 설계: {r["current_design_line"]} — {status(r)}']
        else:
            out[n] = f'{line} — {status(r)}'

HEADER = (f'> **{DATE} — 오너 요청:** 오너가 {DATE}에 이 백로그의 스크립트·서버 검증을 요청했다. 항목별 결과는 '
          f'[`{MATRIX}.md`](validation/RELEASE_VALIDATION_MATRIX_2026-12-20.md) (같은 id, 줄 번호는 `main` 306d6ae8 기준). '
          '원문은 지우지 않았다.')
OLD = ('Automated build and smoke coverage does not replace the following human gameplay checks. Entries\n'
       'remain **LIVE PENDING** until a human records an observed result.')
NEW = ('Automated build and smoke coverage does not replace the following human gameplay checks **for EYES items**: '
       f'AUTO 항목은 자동 증거로 닫고, EYES 항목은 여전히 사람 확인 필요 ({DATE}). Entries\n'
       'without an automated PASS remain **LIVE PENDING** until a human records an observed result.')

res = []
for i, line in enumerate(lines):
    res.append(out.get(i, line))
    res.extend(after.get(i, []))
    if i == 0:
        res.extend(['', HEADER])
text = '\n'.join(res)
assert OLD in text
text = text.replace(OLD, NEW)


def count(prefix):
    sel = [r for r in rows if r['id'].startswith(prefix)]
    c = {k: sum(1 for r in sel if r['result'] == k) for k in ('PASS', 'PARTIAL', 'FAIL', 'BLOCKED', 'EYES', 'DECISION', 'NOT RUN')}
    return c


ROLL_OLD = text[text.index('| ACT-03 royal chest |'):text.index('Overall: **LIVE VALIDATION PENDING**')]
roll = []
for prefix, name, rng, extra in (('LV-ACT-03', 'ACT-03 royal chest', 'R-01 … R-12', 'R-12 (SECONDARY)'),
                                 ('LV-ACT-04', 'ACT-04 accessories', 'A-01 … A-15', 'A-01 (T1 acquisition)'),
                                 ('LV-ACT-05', 'ACT-05 Sky Tower', 'S-01 … S-10', 'S-09, S-07 if no hit')):
    c = count(prefix)
    roll.append(f'| {name} | {rng} | {c["PASS"]} (AUTO, {DATE}) | {c["FAIL"]} | {extra}; AUTO PARTIAL {c["PARTIAL"]}, '
                f'EYES {c["EYES"]}, DECISION {c["DECISION"]}, BLOCKED {c["BLOCKED"]} |')
text = text.replace(ROLL_OLD, '\n'.join(roll) + '\n\n')
c175 = {}
for r in rows:
    if r['source_line'] and re.match(r'^\s*- \[ \]', lines[int(r['source_line'].rsplit(':', 1)[1]) - 1]):
        c175[r['result']] = c175.get(r['result'], 0) + 1
text = text.replace('Overall: **LIVE VALIDATION PENDING** (no result recorded).',
                    '~~Overall: **LIVE VALIDATION PENDING** (no result recorded).~~ '
                    f'Overall ({DATE}, automated): the 175 checkbox items are ' + ', '.join(f'{k} {v}' for k, v in sorted(c175.items()))
                    + '. EYES, PARTIAL remainders and DECISION items stay **LIVE VALIDATION PENDING**; see the matrix.')
open(os.path.join(ROOT, PATH), 'w', encoding='utf-8').write(text)
print('marked', len(out), 'lines; inserted', sum(len(v) for v in after.values()), 'lines;', c175)
