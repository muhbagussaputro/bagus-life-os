#!/usr/bin/env bash
# Build the full dependency graph (including Google Identity and its resources).
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME}"
BUILD="${BUILD_TOOLS_DIR:-$ANDROID_HOME/build-tools/35.0.0}"
OUT="${APK_OUT:-$PWD/build/Bagus-Life-OS-v1.11.0.apk}"
mkdir -p "$(dirname "$OUT")"
if [[ -x ./gradlew ]]; then ./gradlew :app:assembleRelease
else gradle :app:assembleRelease
fi
export APP_SIGN_PASSWORD="$(cat private-signing/password.txt)"
"$BUILD/apksigner" sign --ks private-signing/lifeos.p12 --ks-key-alias lifeos --ks-pass env:APP_SIGN_PASSWORD --key-pass env:APP_SIGN_PASSWORD --out "$OUT" app/build/outputs/apk/release/app-release-unsigned.apk
unset APP_SIGN_PASSWORD
"$BUILD/apksigner" verify --verbose --print-certs "$OUT"
