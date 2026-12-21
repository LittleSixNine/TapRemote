#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
cache=${REMOTE_CACHE:-.cache}
if [[ ! -f "$cache/reference/ref.tar.gz" ]]; then
 echo "Run bash prepare.sh first" >&2
 exit 1
fi
export PATH="$JAVA_HOME/bin:$PATH"
lib=$cache/kotlin
std=$cache/kotlin-stdlib-2.0.21.jar
sdk=${ANDROID_JAR:-${ANDROID_HOME:-}/platforms/android-35/android.jar}
bt=${BUILD_TOOLS:-${ANDROID_HOME:-}/build-tools/35.0.0}
mkdir -p build
compile() {
 java -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -language-version 2.0 -jvm-target 1.8 "$@"
}
source protocol.sh
cpLib="$std:$deps:build/protocol.jar"
compile -classpath "$cpLib" src/main/kotlin src/test/kotlin "$fixtures/companion/FakeAppleTv.kt" "$fixtures/pairing/FakeAccessory.kt" "$fixtures/srp/TestSrpServer.kt" -d build/tests.jar
java -cp "build/tests.jar:$cpLib" com.tapremote.android.AppleTvRemoteTestKt
java -cp "build/tests.jar:$cpLib" com.tapremote.android.LoopbackTest
java -cp "build/tests.jar:$cpLib" com.tapremote.android.ArtworkTest
java -cp "build/tests.jar:$cpLib" com.tapremote.android.InfraredTest
python3 tools/check-locales.py
if [[ ${1:-} == test ]]; then exit 0; fi
# Stage only verified artwork, never the entire dependency cache.
stage=$(mktemp -d build/stage.XXXXXX)
assets="$stage/assets"
trap 'rm -rf "$stage"' EXIT
bash tools/stage-notices.sh "$assets" "$stage/wear-assets"
mkdir -p "$assets/tv-art" "$assets/ir"
cp -R ir/brands "$assets/ir/"
cp ir/catalog.gz "$assets/ir/"
bash tools/stage-tv-art.sh "$cache" "$assets"
mkdir -p "$stage/generated" "$stage/compiled"
"$bt/aapt2" compile --dir res -o build/res.zip
"$bt/aapt2" link -A "$assets" -o "$stage/base.apk" -I "$sdk" --manifest AndroidManifest.xml --java "$stage/generated" build/res.zip
"$bt/aapt2" link -A "$stage/wear-assets" -o "$stage/watch-base.apk" -I "$sdk" --manifest wear/AndroidManifest.xml build/res.zip
javac --release 8 -d "$stage/compiled" "$stage/generated"/com/tapremote/android/R.java
jar cf build/resources.jar -C "$stage/compiled" .
compile -classpath "$cpLib:$sdk:build/resources.jar" src/main/kotlin src/android/kotlin -d build/app.jar
java -cp "$bt/lib/d8.jar" com.android.tools.r8.D8 --min-api 26 --lib "$sdk" --output build/dex.zip build/app.jar build/resources.jar build/protocol.jar "$std" "${jars[@]}"
if [[ -n ${TAPREMOTE_SIGNER:-} ]]; then
 [[ -x "$TAPREMOTE_SIGNER" ]] || { echo "Configured signer unavailable" >&2; exit 1; }
elif [[ ! -f "$cache/debug.jks" ]]; then
 key=$cache/debug.jks
 keytool -genkeypair -keystore "$key" -alias androiddebugkey -storepass android -keypass android -keyalg RSA -validity 3650 -dname CN=AndroidDebug
fi
package_client() {
  local base=$1 target=$2
  python3 - "$base" <<'PYZIP'
import sys,zipfile
with zipfile.ZipFile(sys.argv[1],"a") as apk,zipfile.ZipFile("build/dex.zip") as dex:
    for member in dex.namelist():
        if member.endswith(".dex"): apk.writestr(member,dex.read(member),zipfile.ZIP_DEFLATED)
PYZIP
  "$bt/zipalign" -f 4 "$base" "$stage/aligned.apk"
  if [[ -n ${TAPREMOTE_SIGNER:-} ]]; then
    "$TAPREMOTE_SIGNER" "$stage/aligned.apk" "$target"
  else
    java -jar "$bt/lib/apksigner.jar" sign --ks "$cache/debug.jks" --ks-pass pass:android --out "$target" "$stage/aligned.apk"
  fi
  java -jar "$bt/lib/apksigner.jar" verify --verbose "$target"
  "$bt/zipalign" -c 4 "$target"
}
package_client "$stage/base.apk" build/TapRemote.apk
package_client "$stage/watch-base.apk" build/TapRemote-Wear.apk
