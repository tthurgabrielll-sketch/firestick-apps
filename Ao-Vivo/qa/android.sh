#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
pkg=br.navegador.voz.recuperado.teste
mkdir -p medidas
adb shell wm size 1280x720
adb shell wm density 240
adb install -r -t app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee medidas/instrumentacao.txt
grep -F 'OK (6 tests)' medidas/instrumentacao.txt
adb shell am force-stop "$pkg"
adb shell am start -W -n "$pkg/br.navegador.MainActivity" | tee medidas/inicio.txt
sleep 6
adb shell dumpsys meminfo "$pkg" > medidas/memoria-inicio.txt
adb exec-out screencap -p > medidas/inicio.png
adb shell input keyevent KEYCODE_MENU
sleep 1
adb exec-out screencap -p > medidas/menu.png
adb shell input keyevent KEYCODE_BACK
adb shell input keyevent KEYCODE_DPAD_RIGHT
adb shell input keyevent KEYCODE_DPAD_DOWN
sleep 1
adb exec-out screencap -p > medidas/foco.png
adb shell dumpsys webviewupdate | head -20 > medidas/webview.txt
adb shell "for i in \$(seq 1 20); do input keyevent 19 22 20 21; done"
sleep 10
adb shell dumpsys meminfo "$pkg" > medidas/memoria-fim.txt
adb shell dumpsys cpuinfo | grep -F "$pkg" > medidas/cpu.txt || true
adb shell run-as "$pkg" du -sk . > medidas/dados.txt
adb shell pidof "$pkg"
grep -E 'TOTAL PSS|TOTAL +' medidas/memoria-*.txt
cat medidas/cpu.txt

