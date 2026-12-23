#!/bin/bash
# Merges all feature branches into the given upstream version.
# Usage (inside a full clone): compose.sh <base commit> <branch prefix, e.g. origin/>
# The result is a detached HEAD. Fails on unknown conflicts.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/config.sh"
base=$1
prefix=${2:-}

git config rerere.enabled true

# Replay the merges of the reference branch to learn the solutions of the known conflicts
upstream_base=$(git merge-base "$base" "$prefix$REFERENCE")
for merge in $(git rev-list --reverse --merges --first-parent "$upstream_base..$prefix$REFERENCE"); do
    git checkout -q --detach "$merge^1"
    if ! git merge -q --no-ff --no-commit "$merge^2" >/dev/null 2>&1; then
        git checkout -q "$merge" -- .
        git rerere
    fi
    git reset -q --hard
done

git checkout -q --detach "$base"
for branch in $BRANCHES; do
    echo "Merging $branch"
    if ! git -c rerere.autoupdate=true merge -q --no-ff -m "Merge branch '$branch' into custom" "$prefix$branch"; then
        if [ -n "$(git ls-files -u)" ]; then
            echo "::error::Unknown conflict while merging $branch: $(git diff --name-only --diff-filter=U | tr '\n' ' ')"
            exit 1
        fi
        git commit -q --no-edit
    fi
done

if git grep -nE '^(<<<<<<<|>>>>>>>) ' -- '*.java' '*.xml' '*.gradle'; then
    echo "::error::Conflict markers left in the code"
    exit 1
fi
