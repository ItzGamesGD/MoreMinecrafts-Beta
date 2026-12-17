"""Fetch the vanilla inputs the ST-11 tool renders need, for CI runners (the review sandbox cannot reach Mojang).

usage: python3 -I tools/st11-nether-lava/fetch_vanilla.py VERSION OUT_DIR

Writes OUT_DIR/textures (assets/minecraft/textures/block of the client jar, for st11_preview / st11_plans colours) and
OUT_DIR/reports/blocks.json (server data generator --reports, for st11_candidates.py build --report). Both jars are
checked against the sha1 in Mojang's version manifest.
"""
import hashlib, json, subprocess, sys, urllib.request, zipfile
from pathlib import Path

MANIFEST = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'


def get(url):
    with urllib.request.urlopen(url, timeout=120) as r:
        return r.read()


def jar(info, path):
    data = get(info['url'])
    if hashlib.sha1(data).hexdigest() != info['sha1']:
        sys.exit('sha1 mismatch for ' + info['url'])
    path.write_bytes(data)
    return path


def main():
    version, out = sys.argv[1], Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    versions = json.loads(get(MANIFEST))['versions']
    entry = next((v for v in versions if v['id'] == version), None)
    if entry is None:
        sys.exit('version %s not in the Mojang manifest' % version)
    meta = json.loads(get(entry['url']))
    client = jar(meta['downloads']['client'], out / 'client.jar')
    tex = out / 'textures'
    tex.mkdir(exist_ok=True)
    prefix = 'assets/minecraft/textures/block/'
    n = 0
    with zipfile.ZipFile(client) as z:
        for name in z.namelist():
            if name.startswith(prefix) and name.endswith('.png') and '/' not in name[len(prefix):]:
                (tex / name[len(prefix):]).write_bytes(z.read(name))
                n += 1
    print('textures:', n)
    server = jar(meta['downloads']['server'], out / 'server.jar')
    subprocess.run(['java', '-DbundlerMainClass=net.minecraft.data.Main', '-jar', str(server.resolve()), '--reports',
                    '--output', str((out / 'generated').resolve())], cwd=out, check=True)
    rep = out / 'generated/reports/blocks.json'
    if not rep.exists():
        sys.exit('blocks.json not produced')
    (out / 'reports').mkdir(exist_ok=True)
    (out / 'reports/blocks.json').write_bytes(rep.read_bytes())
    print('blocks report:', out / 'reports/blocks.json')


if __name__ == '__main__':
    main()
