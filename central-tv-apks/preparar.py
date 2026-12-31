#!/usr/bin/env python3
"""Prepare update files locally. Requires Android SDK Build Tools on PATH."""
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys

APPS = {
    'a-cabo': ('com.acabo.tv', 'A-Cabo'),
    'seeyou-web-tv-v1': ('br.com.seeyou.webtv', 'SeeYou-Web-TV'),
    'seeyou-ao-vivo': ('br.com.seeyou.aovivo', 'SeeYou-Ao-Vivo'),
    'youtube-central-tv': ('org.smarttube.stable', 'YouTube'),
}

def inspect(path):
    def run(*args):
        return subprocess.check_output([*args, str(path)], text=True)
    certs = re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]{64})$',
                       run('apksigner', 'verify', '--print-certs'), re.M)
    package = re.search(r"package: name='([^']+)' versionCode='([0-9]+)'",
                        run('aapt2', 'dump', 'badging'))
    if not package or not certs:
        raise SystemExit('Pacote ou certificado ausente')
    return package[1], int(package[2]), sorted(certs)

def prepare(branch, previous, new, output):
    package, name = APPS[branch]
    old_id, old_code, old_keys = inspect(previous)
    app_id, code, keys = inspect(new)
    if old_id != package or app_id != package or keys != old_keys or code <= old_code:
        raise SystemExit('Confira o aplicativo, a versão e a assinatura original')
    output.mkdir(parents=True, exist_ok=False)
    data = {'code': code}
    if branch == 'a-cabo':
        folder = output / 'apk'
        folder.mkdir()
        target = folder / 'A-Cabo.apk'
        manifest = folder / 'version.json'
    else:
        tag = f'{name.lower()}-build-{code}'
        target = output / f'{name}-{code}.apk'
        data['asset'] = tag + '/' + target.name
        manifest = output / 'tv-update.json'
    shutil.copyfile(new, target)
    if inspect(target) != (app_id, code, keys):
        raise SystemExit('Falha na verificação da cópia')
    data['sha256'] = hashlib.sha256(target.read_bytes()).hexdigest()
    manifest.write_text(json.dumps(data) + '\n', encoding='utf-8')
    print(branch, manifest, data)

if __name__ == '__main__':
    if len(sys.argv) != 5 or sys.argv[1] not in APPS:
        raise SystemExit('python3 preparar.py BRANCH anterior.apk novo.apk pasta-nova')
    prepare(sys.argv[1], *map(Path, sys.argv[2:]))
