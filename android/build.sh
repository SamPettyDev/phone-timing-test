#!/usr/bin/env bash
# Builds timing-test.apk with the Android SDK already on GitHub's machines.
set -euo pipefail
cd "$(dirname "$0")"
BT=$(ls -d "$ANDROID_HOME"/build-tools/*/ | grep -E '/[0-9.]+/$' | sort -V | tail -1)
JAR=$(ls "$ANDROID_HOME"/platforms/*/android.jar | grep -E 'android-[0-9]+(\.[0-9]+)?/android.jar$' | sort -V | tail -1)
echo "Using $BT and $JAR"
rm -rf out && mkdir -p out/classes out/dex
"$BT/aapt2" link -o out/base.apk --manifest AndroidManifest.xml -I "$JAR" --min-sdk-version 26 --target-sdk-version 34 --version-code "${GITHUB_RUN_NUMBER:-1}" --version-name "test-${GITHUB_RUN_NUMBER:-1}"
javac -source 11 -target 11 -XDstringConcat=inline -classpath "$JAR" -d out/classes $(find src -name '*.java')
"$BT/d8" --release --min-api 26 --lib "$JAR" --output out/dex $(find out/classes -name '*.class')
(cd out/dex && zip -q ../base.apk classes.dex)
"$BT/zipalign" -f 4 out/base.apk out/aligned.apk
# A fresh throwaway signing key each time: uninstall the old test app before installing a newer one.
keytool -genkeypair -keystore out/key.jks -storepass throwaway -keypass throwaway -alias test -keyalg RSA -validity 3650 -dname "CN=Timing test"
"$BT/apksigner" sign --ks out/key.jks --ks-pass pass:throwaway --out out/timing-test.apk out/aligned.apk
"$BT/apksigner" verify --verbose out/timing-test.apk
