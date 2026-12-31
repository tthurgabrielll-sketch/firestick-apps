set -eu
mkdir -p out/qa
javac -source 8 -target 8 -classpath "$ANDROID_JAR" -d out/qa tests/device/Probe.java
d8 --min-api 23 --lib "$ANDROID_JAR" --output out/qa $(find out/qa -name '*.class')
aapt package -f -M tests/device/AndroidManifest.xml -I "$ANDROID_JAR" -F out/qa/qa.apk
(cd out/qa && zip -q qa.apk classes.dex)
apksigner sign --ks "$KEYSTORE" --ks-pass env:KS_PASS out/qa/qa.apk
