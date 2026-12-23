#!/usr/bin/env python3
"""Creates custom.json for the updater of the app.

Usage: manifest.py <previous custom.json or missing file> <upstream release notes> <download url prefix> <output>
The version comes from the environment (see plan.py).
Top level keys other than "package" are treated as versions by the app, so our own data is kept inside of "package".
"""
import json
import os
import re
import sys

ABIS = ('arm64-v8a', 'armeabi-v7a', 'x86')


def manifest(previous, notes, prefix, env):
    name, code = env['VERSION_NAME'], int(env['VERSION_CODE'])
    changes = [m[1].strip() for m in re.finditer(r'^- (.+)$', notes, re.M)][:10]
    apk = f'{prefix}/SmartTube_custom_{name}'
    package = {f'downloadUrlList_{abi}': [f'{apk}_{abi}.apk'] for abi in ABIS}
    package['downloadUrlList'] = [f'{apk}_universal.apk']
    result = {'package': package, name: {'versionCode': code, 'changelog': changes or [f'Custom build {name}']}}
    old = {k: v for k, v in (previous or {}).items() if k not in ('package', name)}
    for key in sorted(old, key=lambda k: -old[k]['versionCode'])[:9]:
        result[key] = old[key]
    package['build'] = {'inputs': env['INPUTS'], 'upstreamCode': int(env['UPSTREAM_CODE']), 'number': int(env['NUMBER'])}
    return result


if __name__ == '__main__':
    prev_path, notes_path, prefix, out = sys.argv[1:]
    prev = json.load(open(prev_path)) if os.path.exists(prev_path) else None
    with open(out, 'w') as f:
        json.dump(manifest(prev, open(notes_path).read(), prefix, os.environ), f, indent=2, ensure_ascii=False)
