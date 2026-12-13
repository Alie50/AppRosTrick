#!/bin/bash
# Builds an Android App Bundle (app.aab) for AppRosTrick without Gradle:
#   aapt2 --proto-format  ->  base module zip  ->  bundletool build-bundle
# Needs: JDK 17, aapt2, d8 (from the android-app toolchain) and bundletool.
#   ./tools/build-aab.sh            # builds build/app.apk first, then app.aab
set -euo pipefail

P=$(cd "$(dirname "$0")/.." && pwd)
SDK_JAR=${SDK_JAR:-$HOME/android-sdk/android-36/android.jar}
SKILL=${SKILL_DIR:-$HOME/.buddy/work/.claude/skills/android-app}
AAB=${AAB:-$P/build/aab}
BT=${BUNDLETOOL:-$HOME/.buddy/tools/bundletool.jar}
BT_VERSION=1.18.3

[ -f "$SDK_JAR" ] || { echo "android.jar missing at $SDK_JAR"; exit 1; }

# 1. the APK build also produces the dex file we reuse in the bundle
APK_BUILDER=$P/build-apk.sh
[ -f "$APK_BUILDER" ] || APK_BUILDER=$SKILL/build-apk.sh
bash "$APK_BUILDER" "$P" >/dev/null

mkdir -p "$(dirname "$BT")"
if [ ! -f "$BT" ]; then
  echo "Downloading bundletool $BT_VERSION ..."
  curl -fsSL -o "$BT" "https://github.com/google/bundletool/releases/download/$BT_VERSION/bundletool-all-$BT_VERSION.jar"
fi

# 2. proto-format resources + manifest
rm -rf "$AAB/module" "$AAB/base-proto.apk" "$AAB/base.zip"
prop() { [ -f "$P/app.properties" ] && sed -n "s/^$1=//p" "$P/app.properties" | head -1 || true; }
VCODE=$(prop versionCode); VCODE=${VCODE:-1}
VNAME=$(prop versionName); VNAME=${VNAME:-1.0}
TSDK=$(prop targetSdk); TSDK=${TSDK:-36}
mkdir -p "$AAB"
aapt2 link -I "$SDK_JAR" --manifest "$P/AndroidManifest.xml" \
  --min-sdk-version 26 --target-sdk-version "$TSDK" --version-code "$VCODE" --version-name "$VNAME" \
  -A "$P/assets" --proto-format -o "$AAB/base-proto.apk"

# 3. base module: manifest/, dex/, resources.pb, assets/
mkdir -p "$AAB/module/base"
(
  cd "$AAB/module/base"
  unzip -q ../../base-proto.apk
  mkdir -p manifest dex
  mv AndroidManifest.xml manifest/
  cp "$P/build/dex/classes.dex" dex/
  python3 - <<'EOF'
import os, zipfile
with zipfile.ZipFile("../../base.zip", "w", zipfile.ZIP_DEFLATED) as z:
    for root, _, files in os.walk("."):
        for f in files:
            p = os.path.join(root, f)[2:]
            z.write(p, p)
EOF
)

# 4. bundle + validate
rm -f "$P/app.aab"
java -jar "$BT" build-bundle --modules="$AAB/base.zip" --output="$P/app.aab"
java -jar "$BT" validate --bundle="$P/app.aab" >/dev/null
echo "Built $P/app.aab"
