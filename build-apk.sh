#!/usr/bin/env bash
# Build with Android SDK platform 35, build tools 35.0.0, Java runtime and ECJ 3.39.0.
# Run from package root: ANDROID_HOME=/path/to/sdk ECJ_JAR=/path/to/ecj.jar ./build-apk.sh
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME}"
: "${ECJ_JAR:?Set ECJ_JAR}"
BUILD="${BUILD_TOOLS_DIR:-$ANDROID_HOME/build-tools/35.0.0}"
PLATFORM="${ANDROID_JAR:-$ANDROID_HOME/platforms/android-35/android.jar}"
OUT="${APK_OUT:-$PWD/build/Bagus-Life-OS-v1.10.0.apk}"
mkdir -p build/gen build/classes build/dex
rm -rf build/classes build/dex; mkdir -p build/classes build/dex
"$BUILD/aapt2" compile --dir app/src/main/res -o build/res.zip
"$BUILD/aapt2" link -A app/src/main/assets -I "$PLATFORM" --manifest app/src/main/AndroidManifest.xml --java build/gen -o build/resources.apk build/res.zip
java -jar "$ECJ_JAR" -source 8 -target 8 -bootclasspath "$PLATFORM:$BUILD/core-lambda-stubs.jar" -d build/classes $(find app/src/main/java build/gen -name '*.java')
"$BUILD/d8" --min-api 26 --lib "$PLATFORM" --output build/dex $(find build/classes -name '*.class')
cp build/resources.apk build/unsigned.apk
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BUILD/zipalign" -f 4 build/unsigned.apk build/aligned.apk
export APP_SIGN_PASSWORD="$(cat private-signing/password.txt)"
"$BUILD/apksigner" sign --ks private-signing/lifeos.p12 --ks-key-alias lifeos --ks-pass env:APP_SIGN_PASSWORD --key-pass env:APP_SIGN_PASSWORD --out "$OUT" build/aligned.apk
unset APP_SIGN_PASSWORD
"$BUILD/apksigner" verify --verbose "$OUT"
