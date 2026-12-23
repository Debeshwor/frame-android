#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

export JAVA_HOME="$HOME/workspace/jdk17"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="$HOME/workspace/android-sdk"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
OUT="build"
rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

"$BT/aapt2" compile --dir res -o "$OUT/compiled.zip"
"$BT/aapt2" link \
  -o "$OUT/unsigned.apk" \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  --java "$OUT/gen" \
  --min-sdk-version 28 \
  --target-sdk-version 34 \
  --version-code 1 \
  --version-name 0.1.0 \
  "$OUT/compiled.zip"

find src "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -encoding UTF-8 -source 11 -target 11 -cp "$ANDROID_JAR" -d "$OUT/classes" @"$OUT/sources.txt"
jar cf "$OUT/classes.jar" -C "$OUT/classes" .
"$BT/d8" --lib "$ANDROID_JAR" --min-api 28 --output "$OUT/dex" "$OUT/classes.jar"

cp "$OUT/unsigned.apk" "$OUT/with-dex.apk"
(cd "$OUT/dex" && zip -q ../with-dex.apk classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/with-dex.apk" "$OUT/aligned.apk"

if [ ! -f frame-android.keystore ]; then
  PASS="$(openssl rand -hex 24)"
  printf '%s' "$PASS" > .keystore-password
  chmod 600 .keystore-password
  keytool -genkeypair -v \
    -keystore frame-android.keystore \
    -alias frameandroid \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$PASS" -keypass "$PASS" \
    -dname "CN=Frame Android, O=Debeshwor, C=IN" >/dev/null
fi

PASS="$(cat .keystore-password)"
"$BT/apksigner" sign \
  --ks frame-android.keystore \
  --ks-key-alias frameandroid \
  --ks-pass "pass:$PASS" \
  --key-pass "pass:$PASS" \
  --out "$OUT/Frame-Android-v0.1.0.apk" \
  "$OUT/aligned.apk"

"$BT/apksigner" verify --verbose "$OUT/Frame-Android-v0.1.0.apk"
"$BT/aapt" dump badging "$OUT/Frame-Android-v0.1.0.apk" | head -5
ls -lh "$OUT/Frame-Android-v0.1.0.apk"
sha256sum "$OUT/Frame-Android-v0.1.0.apk"
