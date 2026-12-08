#!/usr/bin/env bash
# Builds the APK WITHOUT Android Studio / Gradle, using the Debian/Ubuntu packages
#   sudo apt install aapt dalvik-exchange zipalign apksigner openjdk-17-jdk-headless
# and an android.jar (API 34) from an Android SDK:  ANDROID_JAR=/path/to/android.jar
#   tools/build-local.sh [debug|release]
# Release signing: set QPX_KEYSTORE, QPX_STORE_PASSWORD, QPX_KEY_ALIAS, QPX_KEY_PASSWORD (else a local test key is made).
set -euo pipefail
cd "$(dirname "$0")/.."
TYPE="${1:-release}"
JAR="${ANDROID_JAR:?Set ANDROID_JAR to android.jar of platform 34}"
VERSION_NAME="$(grep versionName app/build.gradle | sed -E 's/.*"(.*)".*/\1/')"
VERSION_CODE="$(grep versionCode app/build.gradle | sed -E 's/[^0-9]*([0-9]+).*/\1/')"
OUT=build-local; rm -rf "$OUT"; mkdir -p "$OUT"/{gen,classes,dex}
ALLOW=$([ "$TYPE" = debug ] && echo true || echo false)
DEBUG=$([ "$TYPE" = debug ] && echo true || echo false)
sed -e "s/\${allowHttp}/$ALLOW/" -e 's|<manifest xmlns:android="http://schemas.android.com/apk/res/android">|<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.qpsetter.exam">|' app/src/main/AndroidManifest.xml > "$OUT/AndroidManifest.xml"

aapt package -f -m -J "$OUT/gen" -M "$OUT/AndroidManifest.xml" -S app/src/main/res -I "$JAR" \
  --min-sdk-version 26 --target-sdk-version 34 --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  --rename-manifest-package com.qpsetter.exam -F "$OUT/app.unsigned.apk"

mkdir -p "$OUT/gen/com/qpsetter/exam"
cat > "$OUT/gen/com/qpsetter/exam/BuildConfig.java" <<JAVA
package com.qpsetter.exam;
public final class BuildConfig { public static final boolean DEBUG = $DEBUG; public static final String VERSION_NAME = "$VERSION_NAME"; public static final int VERSION_CODE = $VERSION_CODE; }
JAVA
javac -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath "$JAR" -d "$OUT/classes" \
  $(find app/src/main/java "$OUT/gen" -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output="$OUT/dex/classes.dex" "$OUT/classes"
(cd "$OUT/dex" && aapt add ../app.unsigned.apk classes.dex >/dev/null)
zipalign -f -p 4 "$OUT/app.unsigned.apk" "$OUT/app.aligned.apk"

if [ -z "${QPX_KEYSTORE:-}" ]; then
  QPX_KEYSTORE="$OUT/test.keystore"; QPX_STORE_PASSWORD=qpsetter; QPX_KEY_ALIAS=qpx; QPX_KEY_PASSWORD=qpsetter
  keytool -genkeypair -keystore "$QPX_KEYSTORE" -storepass "$QPX_STORE_PASSWORD" -keypass "$QPX_KEY_PASSWORD" -alias "$QPX_KEY_ALIAS" \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=QPSetter Exam Test, O=QPSetter, C=IN" >/dev/null 2>&1
  echo "NOTE: signed with a throw-away test key. Use your own keystore for the APK you give to colleges."
fi
apksigner sign --ks "$QPX_KEYSTORE" --ks-pass "pass:$QPX_STORE_PASSWORD" --ks-key-alias "$QPX_KEY_ALIAS" --key-pass "pass:$QPX_KEY_PASSWORD" \
  --out "$OUT/qpsetter-exam-$VERSION_NAME-$TYPE.apk" "$OUT/app.aligned.apk"
apksigner verify "$OUT/qpsetter-exam-$VERSION_NAME-$TYPE.apk"
echo "Built $OUT/qpsetter-exam-$VERSION_NAME-$TYPE.apk"
