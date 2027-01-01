#!/usr/bin/env bash
set -euo pipefail
P=com.acabo.tv
adb shell am force-stop "$P"
adb install -r A-Cabo.apk
adb shell run-as "$P" mkdir -p cache/playlists shared_prefs
python3 - <<'PY'
import hashlib,subprocess,time
paths=["Brasil/0.m3u","Brasil/1.m3u","Brasil/2.m3u","Brasil/3.m3u","Brasil/4.m3u","Brasil/5.m3u","Brasil/6.m3u","Brasil/7.m3u","Filmes/8.m3u","Series/9.m3u","Extras/filmes-series-br.m3u","Filmes/11.m3u","Series/12.m3u","Extras/filmes-hd.m3u","Series/14.m3u","Brasil/15.m3u","countries/br.m3u"]
def entry(name,group,slug):
    return f'#EXTINF:-1 group-title="{group}",{name}\nhttps://example.invalid/{slug}\n'
data={0:entry("Globo MG HD","Abertos","mg.m3u8")+entry("Globo RJ","Abertos","rj.m3u8")+entry("Band","Abertos","band.m3u8"),1:entry("Globo SP","Abertos","sp.m3u8"),8:entry("Filme Alfa","Aventura","alpha.mp4"),9:entry("Série Beta S01E01","Drama","beta1.mp4")+entry("Série Beta S01E02","Drama","beta2.mp4"),11:entry("Filme Gama","Aventura","gamma.mp4"),12:entry("Dorama Zeta S01E01","Doramas","dorama.mp4"),13:entry("Filme Alfa HD","Aventura","alpha2.mp4"),14:entry("Anime Delta S01E01","Animes","anime.mp4")}
xml='<map>'
for i,p in enumerate(paths):
    key=hashlib.sha256(p.encode()).hexdigest()
    # Nonempty fixture for each source to avoid network fallback. All live sources share one channel.
    body=data.get(i,entry("Canal Teste","Abertos","live.m3u8"))
    subprocess.run(["adb","shell",f"run-as { 'com.acabo.tv' } sh -c 'cat > cache/playlists/{key}.m3u'"],input=("#EXTM3U\n"+body).encode(),check=True)
    xml+=f'<long name="updated:{p}" value="{int(time.time()*1000)}"/>'
xml+='</map>'
subprocess.run(["adb","shell","run-as com.acabo.tv sh -c 'cat > shared_prefs/catalog.xml'"],input=xml.encode(),check=True)
PY
adb shell am start -n "$P/.MainActivity"
sleep 12
python3 - <<'PY'
import subprocess,xml.etree.ElementTree as ET,re,time
def screen():
    subprocess.run(["adb","shell","uiautomator","dump","/sdcard/catalog.xml"],check=True,stdout=subprocess.DEVNULL)
    return ET.fromstring(subprocess.check_output(["adb","exec-out","cat","/sdcard/catalog.xml"]))
def tap(tree,text):
    n=next(n for n in tree.iter("node") if n.get("text")==text)
    x,y,w,h=map(int,re.findall(r"\d+",n.get("bounds")))
    subprocess.run(["adb","shell","input","tap",str((x+w)//2),str((y+h)//2)],check=True)
root=screen()
texts=[n.get("text","") for n in root.iter("node")]
print("Home:",texts)
assert all(x in texts for x in ["Filmes","Séries","Animes","Doramas","Ao vivo"]),"menu"
assert "Guia" not in texts,"live pane must be hidden behind catalogue"
for _ in range(5):
    root=screen()
    focus=next((n.get("text","") for n in root.iter("node") if n.get("focused")=="true"),"")
    if focus=="Filmes":break
    key="20" if focus=="Início" else "21"
    subprocess.run(["adb","shell","input","keyevent",key],check=True)
    time.sleep(.3)
else:
    raise AssertionError("D-pad could not focus Films")
subprocess.run(["adb","shell","input","keyevent","23"],check=True)
time.sleep(2);root=screen();texts=[n.get("text","") for n in root.iter("node")];print("Movies:",texts)
assert "Filme Alfa" in texts and "Filme Gama" in texts,"merged movies missing"
assert texts.count("Filme Alfa")==1,"duplicate film displayed"
tap(root,"Séries");time.sleep(2);root=screen();texts=[n.get("text","") for n in root.iter("node")];print("Series:",texts)
assert "Série Beta" in texts,"series grouped"
tap(root,"Ao vivo");time.sleep(2);root=screen();names=[n.get("text","") for n in root.iter("node")];print("Live:",names)
assert names.index("Globo SP")<names.index("Globo RJ")<names.index("Globo MG"),"regional order"
PY
adb logcat -b crash -d
