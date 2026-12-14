#!/bin/bash
# Builds OverDrive Remote without Gradle (same approach as CoxyDash):
# aapt -> kotlinc -> dx -> zipalign -> apksigner
# Ubuntu aapt reads up to android-33: set AAPT_JAR to that platform jar if android.jar is newer.
# Usage: ./build.sh <android.jar> <kotlinc dir> <out.apk> [versionCode] [versionName]
set -euo pipefail
SRC=$(cd "$(dirname "$0")" && pwd)
JAR=${1:?android.jar}; KOTLINC=${2:?kotlinc dir}; OUT=${3:?out apk}
VC=${4:-2}; VN=${5:-1.1}
W=$(mktemp -d); M=$SRC/app/src/main
trap 'rm -rf "$W"' EXIT

sed 's|<manifest xmlns:android="http://schemas.android.com/apk/res/android">|<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.overdrive.remote">|' \
  "$M/AndroidManifest.xml" > "$W/AndroidManifest.xml"
mkdir -p "$W/gen" "$W/obj" "$W/dex"

aapt package -f -m -J "$W/gen" -M "$W/AndroidManifest.xml" -S "$M/res" -I "${AAPT_JAR:-$JAR}" -F "$W/app.unsigned.apk" \
  --min-sdk-version 26 --target-sdk-version 35 --version-code "$VC" --version-name "$VN" -0 arsc

# Android has no LambdaMetafactory and dx does not desugar: compile lambdas/SAMs as classes
"$KOTLINC/bin/kotlinc" -nowarn -jvm-target 1.8 -Xlambdas=class -Xsam-conversions=class -Xstring-concat=inline -cp "$JAR" -d "$W/obj" \
  $(find "$W/gen" -name '*.java') $(find "$M/java" -name '*.kt')
javac -nowarn -Xlint:-options -source 8 -target 8 -encoding UTF-8 -bootclasspath "$JAR" -cp "$W/obj" -d "$W/obj" \
  $(find "$W/gen" -name '*.java')

# Kotlin standard library, minus the Java 9 module descriptor dx can't read
cp "$KOTLINC/lib/kotlin-stdlib.jar" "$W/stdlib.jar"
zip -q -d "$W/stdlib.jar" 'META-INF/versions/*' >/dev/null 2>&1 || true

dalvik-exchange --dex --min-sdk-version=26 --output="$W/classes.dex" "$W/obj" "$W/stdlib.jar"
(cd "$W" && aapt add -f app.unsigned.apk classes.dex >/dev/null)
zipalign -f -p 4 "$W/app.unsigned.apk" "$W/app.aligned.apk"
# Signing key: KEYSTORE / KEYSTORE_PASS / KEY_ALIAS, or keystore/overdrive-remote.jks (not in the public repo)
KS=${KEYSTORE:-$SRC/keystore/overdrive-remote.jks}
apksigner sign --ks "$KS" --ks-pass "pass:${KEYSTORE_PASS:-odremote}" --key-pass "pass:${KEYSTORE_PASS:-odremote}" \
  --ks-key-alias "${KEY_ALIAS:-odremote}" --out "$OUT" "$W/app.aligned.apk"
echo "built $OUT"
