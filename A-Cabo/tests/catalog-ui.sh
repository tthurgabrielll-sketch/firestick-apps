#!/usr/bin/env bash
set -euo pipefail
P=com.acabo.tv
adb shell am force-stop "$P"
adb install -r A-Cabo.apk
adb shell am force-stop "$P"
adb shell pm clear "$P"
adb shell run-as "$P" mkdir -p cache/playlists shared_prefs
adb shell run-as "$P" rm -f cache/unified-v26.bin.gz cache/live-v26.bin.gz
media=$(mktemp -d)
# Full HD fixture, low-complexity original monochrome frames; HLS path intentionally has no suffix.
ffmpeg -hide_banner -loglevel error -f lavfi -i color=c=blue:s=1920x1080:r=10 -t 90 -c:v libx264 -preset ultrafast -pix_fmt yuv420p -g 20 -sc_threshold 0 -hls_time 2 -hls_list_size 0 -hls_playlist_type vod "$media/test.m3u8"
cp "$media/test.m3u8" "$media/linear"
python3 -m http.server 8766 --directory "$media" >/tmp/acabo-catalog-http.log 2>&1 &
server=$!
cleanup() {
  status=$?
  if [ "$status" -ne 0 ]; then
    adb logcat -b crash -d || true
    adb logcat -d -s ACabo:I AndroidRuntime:E || true
    adb shell dumpsys activity activities | tail -80 || true
  fi
  kill "$server" 2>/dev/null || true
  rm -rf "$media"
  adb reverse --remove tcp:8766 || true
  return "$status"
}
trap cleanup EXIT
adb reverse tcp:8766 tcp:8766
python3 - <<'PY'
import hashlib,subprocess,time
paths=["Brasil/0.m3u","Brasil/1.m3u","Brasil/2.m3u","Brasil/3.m3u","Brasil/4.m3u","Brasil/5.m3u","Brasil/6.m3u","Brasil/7.m3u","Filmes/8.m3u","Series/9.m3u","Extras/filmes-series-br.m3u","Filmes/11.m3u","Series/12.m3u","Extras/filmes-hd.m3u","Series/14.m3u","Brasil/15.m3u","countries/br.m3u","Extras/br.m3u","categories/sports.m3u","Extras/movies.m3u","Extras/pt.m3u","Brasil/tblack.m3u","Brasil/alandlon.m3u"]
def entry(name,group,slug):
    url="http://127.0.0.1:8766/linear" if slug=="sp.m3u8" else "http://127.0.0.1:8766/missing.mp4" if slug=="sp-bad" else "http://127.0.0.1:8766/sem-sinal.mp4" if slug=="dead-sbt" else "https://example.invalid/"+slug
    return f'#EXTINF:-1 group-title="{group}",{name}\n{url}\n' 
data={6:entry("SBT","Abertos","dead-sbt"),17:entry("Globo SP HD","Abertos","sp-bad")+entry("X Sports","Esportes","xsports.m3u8"),18:entry("Tennis Channel","Sports","tennis.m3u8"),19:entry("Discovery","Cinema","discovery.m3u8"),0:entry("Globo MG HD","Abertos","mg.m3u8")+entry("Globo RJ","Abertos","rj.m3u8")+entry("Band","Abertos","band.m3u8"),1:entry("Globo SP","Abertos","sp.m3u8"),8:entry("Filme Alfa","Aventura","alpha.mp4"),9:entry("Série Beta S01E01","Drama","beta1.mp4")+entry("Série Beta S01E02","Drama","beta2.mp4"),11:entry("Filme Gama","Aventura","gamma.mp4"),12:entry("Dorama Zeta S01E01","Doramas","dorama.mp4"),13:entry("Filme Alfa HD","Aventura","alpha2.mp4"),14:entry("Anime Delta S01E01","Animes","anime.mp4")}
# Stress the live-only parse with mixed movies and clearly foreign linear entries.
data[0]+=entry("Rádio Alfa","Rádios - Música","radio.m3u8")+entry("Globo SP [HD] (fonte 5)","Abertos","sp.m3u8")
data[0]+="".join(entry("ZZZ Filme "+str(n),"VOD","movie/fixture"+str(n)+".mp4") for n in range(5000))
data[0]+="".join(f'#EXTINF:-1 tvg-id="foreign{n}.cn" tvg-language="Chinese" group-title="China",Foreign {n}\nhttps://example.invalid/foreign{n}.m3u8\n' for n in range(800))
xml='<map>' 
for i,p in enumerate(paths):
    key=hashlib.sha256(p.encode()).hexdigest()
    # Nonempty fixture for each source to avoid network fallback. All live sources share one channel.
    body=data.get(i,entry("Canal Teste","Abertos","live.m3u8"))
    subprocess.run(["adb","shell",f"run-as { 'com.acabo.tv' } sh -c 'cat > cache/playlists/{key}.m3u'"],input=("#EXTM3U\n"+body).encode(),check=True)
    xml+=f'<long name="updated:{p}" value="{int(time.time()*1000)}"/>'
xml+='</map>'
subprocess.run(["adb","shell","run-as com.acabo.tv sh -c 'cat > shared_prefs/catalog.xml'"],input=xml.encode(),check=True)
# Prevent the real Central from overwriting the local fixtures while this test runs.
now=int(time.time()*1000)
hub=f'<map><long name="checked" value="{now}"/><long name="apkTime" value="{now}"/></map>'
subprocess.run(["adb","shell","run-as com.acabo.tv sh -c 'cat > shared_prefs/hub.xml'"],input=hub.encode(),check=True)
PY
adb logcat -c
adb shell am start --ez fixture_mode true -n "$P/.MainActivity"
for i in $(seq 1 30); do
  if adb logcat -d -s ACabo:I | grep -q "Video frame rendered"; then break; fi
  sleep 1
done
adb logcat -d -s ACabo:I | grep "AutoTune Globo SP"
adb logcat -d -s ACabo:I | grep "Tune source 2/2 Globo SP"
adb logcat -d -s ACabo:I | grep "Video frame rendered"
python3 - <<'PY'
import subprocess,xml.etree.ElementTree as ET,re,time
def screen():
    # Android 9's UiAutomation sometimes returns a null root just after a transition.
    # Remove stale dumps and retry a fresh tree rather than accepting old UI state.
    for attempt in range(6):
        subprocess.run(["adb","shell","rm","-f","/sdcard/catalog.xml"],check=True)
        subprocess.run(["adb","shell","uiautomator","dump","/sdcard/catalog.xml"],stdout=subprocess.DEVNULL)
        try:
            data=subprocess.check_output(["adb","exec-out","cat","/sdcard/catalog.xml"],stderr=subprocess.DEVNULL)
            root=ET.fromstring(data)
            if root.tag=="hierarchy" and len(list(root.iter("node")))>2: return root
        except (ET.ParseError,subprocess.CalledProcessError): pass
        time.sleep(1)
        if attempt==1:
            subprocess.run(["adb","shell","dumpsys","window","windows"],stdout=open("/tmp/acabo-windows.log","w"))
            print([x for x in open("/tmp/acabo-windows.log") if "mCurrentFocus" in x or "mFocusedApp" in x])
            subprocess.run(["adb","shell","input","keyevent","22"],check=True)
    shot("A-Cabo-janela.png")
    raise AssertionError("No current Android accessibility tree")
def shot(name):
    with open(name,"wb") as f: subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=True)
def tap(tree,text):
    n=next(n for n in tree.iter("node") if n.get("text","").casefold()==text.casefold())
    x,y,w,h=map(int,re.findall(r"\d+",n.get("bounds")))
    subprocess.run(["adb","shell","input","tap",str((x+w)//2),str((y+h)//2)],check=True)
root=screen()
texts=[n.get("text","") for n in root.iter("node")]
print("Default live:",texts);shot("A-Cabo-live.png")
assert any("1080p" in x for x in texts),"Full HD playback resolution"
assert not any("Rádio Alfa" in x for x in texts),"audio excluded from TV"
assert any("Menu abre diagnóstico" in x for x in texts),"remote hint"
# Confirm the preview aspect ratio after the first layout pass.
surface=next(n for n in root.iter("node") if n.get("class")=="android.view.SurfaceView") if any(n.get("class")=="android.view.SurfaceView" for n in root.iter("node")) else None
if surface is not None:
    x,y,x2,y2=map(int,re.findall(r"\d+",surface.get("bounds")))
    assert abs((x2-x)/(y2-y)-16/9)<.08,"uncropped 16:9 preview"
assert not any("Foreign" in x for x in texts),"foreign channels excluded"
assert all(x in texts for x in ["Filmes","Séries","Animes","Doramas","Ao vivo","Guia"]),"persistent menu and default live pane"
assert texts.index("Ao vivo")<texts.index("Início")<texts.index("Filmes"),"live first"
assert texts.index("Globo SP")<texts.index("Globo RJ")<texts.index("Globo MG"),"regional order"
# Real remote navigation: left from the live list to menu, then down twice.
subprocess.run(["adb","shell","input","keyevent","21"],check=True)
time.sleep(.3)
root=screen()
focus=next((n.get("text","") for n in root.iter("node") if n.get("focused")=="true"),"")
print("Left focus:",focus)
assert focus=="Ao vivo","D-pad to live nav"
for _ in range(2): subprocess.run(["adb","shell","input","keyevent","20"],check=True)
subprocess.run(["adb","shell","input","keyevent","23"],check=True)
time.sleep(5);root=screen();texts=[n.get("text","") for n in root.iter("node")];print("Movies:",texts)
assert "Guia" not in texts,"live pane not visible on Movies"
assert "Filme Alfa" in texts and "Filme Gama" in texts,"merged movies missing"
assert texts.count("Filme Alfa")==1,"duplicate film displayed"
# The mixed list is intentionally deferred until entering VOD. All 5000 titles must then appear.
for _ in range(8):
    if any("5002 títulos" in x for x in texts):break
    time.sleep(1);root=screen();texts=[n.get("text","") for n in root.iter("node")]
print("Full VOD:",texts[:30])
assert any("5002 títulos" in x for x in texts),"full mixed VOD catalog retained"
shot("A-Cabo-filmes.png")
tap(root,"Séries");time.sleep(2);root=screen();texts=[n.get("text","") for n in root.iter("node")];print("Series:",texts)
assert "Série Beta" in texts,"series grouped"
tap(root,"Ao vivo");time.sleep(2);root=screen();names=[n.get("text","") for n in root.iter("node")];print("Live:",names)
assert names.index("Globo SP")<names.index("Globo RJ")<names.index("Globo MG"),"regional order"
tap(root,"Favoritos");time.sleep(1);root=screen();names=[n.get("text","") for n in root.iter("node")];print("Favorites:",names)
assert "Globo SP" in names and "Canal Teste" not in names,"prioritized favorites only"
subprocess.run(["adb","shell","input","keyevent","82"],check=True)
time.sleep(.7)
shot("A-Cabo-menu.png")
# Synchronize the active accessibility window after switching from tap to D-pad.
subprocess.run(["adb","shell","input","keyevent","21"],check=True)
time.sleep(.5);root=screen()
diagnostic=[n.get("text","") for n in root.iter("node")];print("Diagnostic:",diagnostic);shot("A-Cabo-diagnostico.png")
assert "Diagnóstico de canais" in diagnostic and any("vídeo confirmado" in x for x in diagnostic),"device-local diagnosis"
assert any("9 canais" in x for x in diagnostic),"synthetic catalog isolated from external Central"
tap(root,"Ver emissoras");time.sleep(.5);root=screen();diagnostic=[n.get("text","") for n in root.iter("node")];print("Diagnostic channels:",diagnostic)
assert any("Globo SP" in x and "Vídeo confirmado" in x for x in diagnostic),"actual frame recorded"
if not any(x.startswith("SBT") for x in diagnostic):
    # The compact alert dialog may need scrolling to its fourth channel.
    subprocess.run(["adb","shell","input","swipe","320","205","320","105","350"],check=True)
    time.sleep(.5);root=screen()
    diagnostic=[n.get("text","") for n in root.iter("node")];print("Scrolled diagnostic:",diagnostic)
sbt=next(x for x in diagnostic if x.startswith("SBT"))
assert "Suspenso" in sbt, "definitive failure must suspend SBT fixture"
tap(root,sbt);time.sleep(.4);root=screen()
cause=[n.get("text","") for n in root.iter("node")]
print("Failure detail:",cause)
assert any("Endereço não encontrado" in x for x in cause),"definitive HTTP failure reason"
subprocess.run(["adb","shell","input","keyevent","4"],check=True)
time.sleep(.4);root=screen()
names=[n.get("text","") for n in root.iter("node")]
print("After failed SBT:",names)
assert "SBT" not in names,"fully failed channel must not stay in live list"
subprocess.run(["adb","shell","am","send-trim-memory","com.acabo.tv","RUNNING_LOW"],check=False)
time.sleep(1);root=screen()
assert any(n.get("text")=="Ao vivo" for n in root.iter("node")),"still responsive after memory trim"
PY
adb shell am force-stop "$P"
adb logcat -c
adb shell am start --ez fixture_mode true -n "$P/.MainActivity"
for i in $(seq 1 20); do
  if adb logcat -d -s ACabo:I | grep -q "Video frame rendered"; then break; fi
  sleep 1
done
adb logcat -d -s ACabo:I | grep "Fast index restored"
adb logcat -d -s ACabo:I | grep "AutoTune Globo SP"
adb logcat -d -s ACabo:I | grep "Video frame rendered"
adb logcat -b crash -d
# One compact TV viewport and one larger viewport. Avoid assertions about physical speed.
adb shell wm size 360x640
adb shell am force-stop "$P"
adb shell am start --ez fixture_mode true -n "$P/.MainActivity"
sleep 4
compact_ok=0
for i in $(seq 1 6); do
  adb shell rm -f /sdcard/compact.xml
  adb shell uiautomator dump /sdcard/compact.xml || true
  if adb exec-out cat /sdcard/compact.xml | grep "Ao vivo" >/dev/null; then compact_ok=1; break; fi
  sleep 1
done
test "$compact_ok" = 1
adb exec-out screencap -p > A-Cabo-compacto.png
adb shell wm size reset
