#!/usr/bin/env bash
set -euo pipefail
apk="$1"
pkg=br.com.seeyou.aovivo
if [[ ! -e /dev/kvm ]]; then
  echo "::warning::Android 14 native test not run: runner lacks /dev/kvm. Compilation and other tests remain required."
  exit 0
fi
sudo chmod a+rw /dev/kvm
sdkmanager "emulator" "system-images;android-34;google_apis;x86_64"
if ! "$ANDROID_HOME/emulator/emulator" -accel-check; then
  echo "::warning::Android 14 native test not run: virtualization unavailable."
  exit 0
fi
echo no | avdmanager create avd --force --name seeyou-api34 --package 'system-images;android-34;google_apis;x86_64' --device pixel_2
"$ANDROID_HOME/emulator/emulator" -avd seeyou-api34 -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot -memory 2048 > /tmp/seeyou-emulator.log 2>&1 &
emu=$!
trap 'adb emu kill >/dev/null 2>&1 || true; kill "$emu" 2>/dev/null || true' EXIT
if ! timeout 90 adb wait-for-device; then
  tail -100 /tmp/seeyou-emulator.log || true
  echo "::warning::Android 14 native test not run: emulator did not connect to ADB; APK not yet installed."
  exit 0
fi
for i in $(seq 1 45); do
  if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then break; fi
  sleep 3
done
if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" != 1 ]]; then
  tail -100 /tmp/seeyou-emulator.log || true
  echo "::warning::Android 14 native test not run: Android did not finish booting before installation."
  exit 0
fi
adb shell wm dismiss-keyguard
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell svc wifi disable
adb shell svc data disable
# Test the same release build without using the production signing key on the test device.
keytool -genkeypair -keystore /tmp/seeyou-test.jks -storepass android -keypass android -alias test -dname 'CN=Local emulator test' -keyalg RSA -keysize 2048 -validity 1
"$ANDROID_HOME/build-tools/35.0.0/zipalign" -f -p 4 "$apk" /tmp/seeyou-test-aligned.apk
"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign --ks /tmp/seeyou-test.jks --ks-pass pass:android --key-pass pass:android --out /tmp/seeyou-test.apk /tmp/seeyou-test-aligned.apk
adb install /tmp/seeyou-test.apk
adb logcat -c
adb shell am start -W -n "$pkg/br.com.seeyou.webtv.MainActivity" | tee /tmp/seeyou-start.txt
grep -q 'Status: ok' /tmp/seeyou-start.txt
sleep 15
adb shell pidof "$pkg"
adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | grep -F "$pkg"
adb logcat -d -s SeeYouStartup | tee /tmp/seeyou-startup-log
grep -F 'WebView initialized; touch=true' /tmp/seeyou-startup-log
# A failed connection must leave a native recovery screen, not close the app.
adb shell uiautomator dump /sdcard/seeyou-ui.xml
adb pull /sdcard/seeyou-ui.xml /tmp/seeyou-ui.xml
grep -q 'Controles e atualizações' /tmp/seeyou-ui.xml
# Reopen after force-stop with preserved data.
adb shell am force-stop "$pkg"
adb shell am start -W -n "$pkg/br.com.seeyou.webtv.MainActivity" | grep 'Status: ok'
sleep 5
adb shell pidof "$pkg"
adb logcat -d -b crash | tee /tmp/seeyou-crash-log
if grep -Fq "Process: $pkg," /tmp/seeyou-crash-log; then exit 1; fi
echo 'PASS Android 14 mobile: offline cold start, touch detection, native menu and relaunch; no app crash.'
