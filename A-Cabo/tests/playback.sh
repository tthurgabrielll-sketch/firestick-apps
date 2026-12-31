set -eu
adb install A-Cabo.apk
adb reverse tcp:8765 tcp:8765
mkdir -p /tmp/acabo-media
ffmpeg -loglevel error -f lavfi -i testsrc2=size=480x360:rate=15 -t 45 -an -c:v libx264 -preset ultrafast -movflags +faststart /tmp/acabo-media/test.mp4
python3 -m http.server 8765 --bind 127.0.0.1 --directory /tmp/acabo-media &
server=$!
trap 'kill "$server"; adb logcat -d | grep -Ei "acabo|ExoPlayer|AndroidRuntime" | tail -40' EXIT
key=$(printf countries/br.m3u | sha256sum | cut -d' ' -f1)
adb shell run-as com.acabo.tv mkdir -p cache/playlists shared_prefs
printf '#EXTM3U\n#EXTINF:-1,Teste 4x3\nhttp://127.0.0.1:8765/test.mp4\n' | adb shell "run-as com.acabo.tv sh -c 'cat > cache/playlists/$key.m3u'"
printf '<map><long name="updated:countries/br.m3u" value="%s"/></map>' "$(date +%s000)" | adb shell "run-as com.acabo.tv sh -c 'cat > shared_prefs/catalog.xml'"
adb shell wm density 160
adb shell input keyevent 82
adb shell am start -n com.acabo.tv/.MainActivity
sleep 12
adb shell uiautomator dump /sdcard/screen.xml
adb exec-out cat /sdcard/screen.xml > screen.xml
python3 - <<'PYTHON'
import xml.etree.ElementTree as et,re,subprocess
nodes=list(et.parse("screen.xml").iter("node"))
print([(n.get("text"),n.get("focused")) for n in nodes if n.get("text")][:20])
n=next(n for n in nodes if n.get("text")=="Teste 4x3")
a,b,c,d=map(int,re.findall(r"\d+",n.get("bounds")))
subprocess.run(["adb","shell","input","tap",str((a+c)//2),str((b+d)//2)],check=True)
PYTHON
sleep 8
adb logcat -d -s ACabo:I | grep 'Video frame rendered'
python3 - <<'PYTHON'
import xml.etree.ElementTree as et,re,subprocess
n=next(n for n in et.parse("screen.xml").iter("node") if n.get("text")=="Teste 4x3")
a,b,c,d=map(int,re.findall(r"\d+",n.get("bounds")))
subprocess.run(["adb","shell","input","tap",str((a+c)//2),str((b+d)//2)],check=True)
PYTHON
sleep 2
for i in 1 2 3 4 5; do adb shell input keyevent 20; sleep 0.6; done
sleep 1
adb shell input keyevent 4
sleep 2
adb logcat -d -s ACabo:I | grep 'Fullscreen true'
adb logcat -d -s ACabo:I | grep 'Picture 1'
for mode in 0 2 3; do adb logcat -d -s ACabo:I | grep "Picture $mode"; done
adb logcat -d -s ACabo:I | grep 'Fullscreen false'
adb shell dumpsys activity activities | grep 'mResumedActivity.*com.acabo.tv'
