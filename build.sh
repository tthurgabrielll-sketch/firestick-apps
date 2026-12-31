#!/bin/bash
set -eu
: "${ANDROID_JAR:?}" "${KEYSTORE:?}" "${KS_PASS:?}"
mkdir -p out/classes
javac -encoding UTF-8 -source 8 -target 8 -classpath "$ANDROID_JAR" -d out/classes src/*.java
d8 --min-api 23 --lib "$ANDROID_JAR" --output out $(find out/classes -name '*.class')
aapt package -f -M AndroidManifest.xml -A assets -S res -I "$ANDROID_JAR" -F out/base.apk
(cd out && zip -q base.apk classes.dex)
zipalign -f 4 out/base.apk out/aligned.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:KS_PASS --out Internet.apk out/aligned.apk
apksigner verify --verbose Internet.apk
