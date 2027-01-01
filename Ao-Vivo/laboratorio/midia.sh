#!/usr/bin/env bash
# Teste de instalação e de mídia local em emulador limpo, sem usar contas pessoais.
set -euo pipefail
app=br.navegador.voz.recuperado.teste
apk=Ao-Vivo/app/build/outputs/apk/debug/app-debug.apk
mkdir -p laboratorio medidas
tools="$ANDROID_HOME/build-tools/35.0.0"
"$tools/apksigner" verify --verbose --print-certs "$apk" | tee medidas/assinatura.txt
adb shell wm size 1280x720
adb shell wm density 240
adb install -t "$apk"
adb shell am start -W -n "$app/br.navegador.MainActivity" | tee medidas/inicializacao.txt
sleep 6
adb shell pidof "$app"
adb shell dumpsys meminfo "$app" > medidas/ram-inicial.txt
adb exec-out screencap -p > medidas/tela-inicial.png
adb shell input keyevent KEYCODE_MENU
sleep 1
adb exec-out screencap -p > medidas/menu.png
adb shell input keyevent KEYCODE_BACK
sleep 1
adb shell input keyevent KEYCODE_DPAD_DOWN
adb shell input keyevent KEYCODE_DPAD_DOWN
adb shell input keyevent KEYCODE_DPAD_CENTER
sleep 2
adb shell uiautomator dump /sdcard/dialog.xml >/dev/null
adb exec-out cat /sdcard/dialog.xml > medidas/dialogo.xml
if grep -q 'Adicionar atalho' medidas/dialogo.xml; then echo "Diálogo de atalho aberto com o D-pad"; fi
adb shell input keyevent KEYCODE_BACK
sleep 1
adb shell input keyevent KEYCODE_BACK
adb shell am force-stop "$app"
adb install -r -t "$apk"
adb shell am start -W -n "$app/br.navegador.MainActivity" > medidas/reabertura.txt
sleep 4
ffmpeg -hide_banner -loglevel error -f lavfi -i testsrc2=size=640x360:rate=24:duration=12 -an -c:v libx264 -movflags +faststart laboratorio/clip.mp4
ffmpeg -hide_banner -loglevel error -f lavfi -i testsrc2=size=320x180:rate=15:duration=5 -an -c:v libvpx -threads 2 -deadline realtime laboratorio/clip.webm
cat > laboratorio/index.html <<'HTML'
<!doctype html><meta name="viewport" content="width=device-width"><style>
body{background:#123;color:white;margin:0}video{width:100vw;height:100vh;object-fit:contain}button{position:fixed;inset:0;width:100%;height:100%;font-size:33px}.ad-banner{position:fixed;inset:0}
</style><video muted playsinline loop preload="auto" id="v" src="/clip.mp4"></video><button id="iniciar">Teste local • OK</button><div class="ad-banner">Anúncio simulado</div>
<script>
function hit(event){fetch('/evento-'+event).catch(()=>{})}
const v=document.querySelector('video');
for(const ev of ['playing','pause','error','seeked','loadedmetadata'])v.addEventListener(ev,()=>hit(ev));
document.addEventListener('fullscreenchange',()=>hit(document.fullscreenElement?'tela-cheia':'saiu-tela-cheia'));
iniciar.onclick=()=>{iniciar.remove();hit('clique');v.play();if(v.requestFullscreen)v.requestFullscreen().catch(()=>hit('sem-fullscreen'))};
setTimeout(()=>{hit(getComputedStyle(document.querySelector('.ad-banner')).display==='none'?'oculto':'visivel')},1000);
const w=document.createElement('video');w.muted=true;w.onloadedmetadata=()=>hit('webm');w.src='/clip.webm';w.preload='metadata';document.body.appendChild(w);
const frame=document.createElement('iframe');frame.src='/interno.html';document.body.appendChild(frame);
</script>
HTML
echo '<script>fetch("/evento-iframe")</script>' > laboratorio/interno.html
for event in playing pause error seeked loadedmetadata tela-cheia saiu-tela-cheia clique sem-fullscreen oculto visivel webm iframe;do touch "laboratorio/evento-$event";done
python3 -u -m http.server 17923 --bind 127.0.0.1 --directory laboratorio > medidas/http.txt 2>&1 &
server=$!
trap 'kill "$server" || true' EXIT
adb reverse tcp:17923 tcp:17923
adb shell "am start -W -n $app/br.navegador.MainActivity -a android.intent.action.SEARCH --es query 'abrir http://127.0.0.1:17923/index.html'"
sleep 5
adb exec-out screencap -p > medidas/pagina.png
adb shell input keyevent KEYCODE_DPAD_CENTER
sleep 6
adb exec-out screencap -p > medidas/video.png
adb shell input keyevent KEYCODE_MEDIA_PAUSE
sleep 2
adb shell input keyevent KEYCODE_MEDIA_PLAY
sleep 3
adb shell input keyevent KEYCODE_MEDIA_FAST_FORWARD
sleep 2
adb shell input keyevent KEYCODE_BACK
sleep 2
adb shell dumpsys meminfo "$app" > medidas/ram-final.txt
pid=$(adb shell pidof "$app" | tr -d '\r')
adb shell top -b -n 2 -d 1 -p "$pid" > medidas/cpu.txt || true
adb shell run-as "$app" du -sk . > medidas/dados.txt
adb shell pidof "$app"
grep 'evento-' medidas/http.txt || true
grep -E 'TOTAL PSS|TOTAL +' medidas/ram-*.txt
grep -q 'GET /index.html' medidas/http.txt
cat > laboratorio/desvio.html <<'HTML'
<!doctype html><meta name="viewport" content="width=device-width"><body><h1>Teste de desvio</h1>
<script>
let win=window.open('http://127.0.0.1:17923/popup.html','_blank');
if(!win)fetch('/popup-recusado');
setTimeout(()=>location.href='https://destino-nao-solicitado.invalid/loja',400);
setTimeout(()=>fetch('/pagina-preservada'),3000);
</script></body>
HTML
echo "Janela" > laboratorio/popup.html
touch laboratorio/popup-recusado laboratorio/pagina-preservada
adb shell "am start -W -n $app/br.navegador.MainActivity -a android.intent.action.SEARCH --es query 'abrir http://127.0.0.1:17923/desvio.html'"
sleep 5
adb exec-out screencap -p > medidas/desvio.png
echo 'conteudo de teste' > laboratorio/arquivo.bin
echo '<!doctype html><meta name="viewport" content="width=device-width"><a style="display:block;width:100vw;height:100vh" href="/arquivo.bin" download>Baixar teste</a>' > laboratorio/download.html
adb shell "am start -W -n $app/br.navegador.MainActivity -a android.intent.action.SEARCH --es query 'abrir http://127.0.0.1:17923/download.html'"
sleep 3
adb shell input keyevent KEYCODE_DPAD_CENTER
sleep 3
adb exec-out screencap -p > medidas/download.png
adb shell uiautomator dump /sdcard/pergunta.xml >/dev/null
adb exec-out cat /sdcard/pergunta.xml > medidas/pergunta.xml
pos=$(python3 - <<'PY'
import re,xml.etree.ElementTree as ET
for e in ET.parse("medidas/pergunta.xml").iter('node'):
 if e.get('text','').lower()=='baixar' and e.get('resource-id','')=='android:id/button1':
  x,y,X,Y=map(int,re.findall('[0-9]+',e.get('bounds')))
  print((x+X)//2,(y+Y)//2)
  break
PY
)
if [[ -n "$pos" ]];then
  adb shell input tap $pos
  sleep 5
  adb shell 'ls -l /sdcard/Download/; sha256sum /sdcard/Download/*arquivo*' > medidas/download.txt || true
  sha256sum laboratorio/arquivo.bin >> medidas/download.txt
fi
adb shell pidof "$app"


