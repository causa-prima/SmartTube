#!/usr/bin/env python3
"""Decides whether a new build is needed and which version it gets.

Usage: plan.py <previous custom.json or missing file> <base ref name> <base commit> <base build.gradle>
               <base contains the branches: true/false> <force: true/false> <branch commits...>
Prints key=value lines for GITHUB_OUTPUT.
"""
import hashlib
import json
import os
import re
import sys


def plan(previous, base_name, base_commit, gradle, contains_branches, force, branch_commits):
    code = int(re.search(r'versionCode\s+(\d+)', gradle)[1])
    name = re.search(r'versionName\s+"([^"]+)"', gradle)[1]
    if not re.fullmatch(r'[0-9A-Za-z.]+', name):
        raise ValueError('Unexpected version name')
    inputs = hashlib.sha256('\n'.join([base_commit] + branch_commits).encode()).hexdigest()[:16]
    last = previous['package'].get('build', {}) if previous else {}

    if not contains_branches:
        return {'build': 'false', 'reason': f'{base_name} is older than the base of the feature branches'}
    if last.get('upstreamCode', 0) > code:
        return {'build': 'false', 'reason': f'{base_name} is older than the last build'}
    if last.get('inputs') == inputs and not force:
        return {'build': 'false', 'reason': 'Nothing changed since the last build'}

    # Several builds of the same upstream version are possible: 33.05-1, 33.05-2...
    number = last['number'] + 1 if last.get('upstreamCode') == code else 1
    if number > 99:
        raise ValueError('Too many builds of the same version')
    return {
        'build': 'true', 'reason': f'New build of {base_name}', 'inputs': inputs, 'upstream_code': code,
        'number': number, 'version_code': code * 100 + number, 'version_name': f'{name}-{number}',
    }


if __name__ == '__main__':
    path, base_name, base_commit, gradle_path, contains, force, *commits = sys.argv[1:]
    prev = json.load(open(path)) if os.path.exists(path) else None
    result = plan(prev, base_name, base_commit, open(gradle_path).read(), contains == 'true', force == 'true', commits)
    for key, value in result.items():
        print(f'{key}={value}')
