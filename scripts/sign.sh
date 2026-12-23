#!/bin/bash
# Signs all apk files. Runs in a separate job, the upstream code never has access to the key.
# Usage: sign.sh <dir with unsigned apk files> <keystore file> ; needs KEY_ALIAS, KEY_STORE_PASSWORD, KEY_PASSWORD
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/config.sh"
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
for apk in "$1"/*.apk; do
    "$tools/zipalign" -f -p 4 "$apk" "$apk.aligned"
    "$tools/apksigner" sign --ks "$2" --ks-key-alias "$KEY_ALIAS" \
        --ks-pass env:KEY_STORE_PASSWORD --key-pass env:KEY_PASSWORD --out "$apk" "$apk.aligned"
    rm -f "$apk.aligned" "$apk.idsig"
    "$tools/apksigner" verify --print-certs "$apk" | grep "SHA-256 digest: $CERTIFICATE_SHA256" > /dev/null || { echo "::error::Wrong certificate"; exit 1; }
done
