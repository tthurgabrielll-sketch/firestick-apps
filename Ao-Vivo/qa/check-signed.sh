#!/usr/bin/env bash
# Teste de instalação e de mídia local em emulador limpo, sem usar contas pessoais.
set -euo pipefail
app=br.navegador.voz.recuperado
apk=apk/Ao-Vivo-$(python3 -c 'import json;print(json.load(open("tv-update.json"))["code"])').apk
mkdir -p laboratorio medidas
tools="$ANDROID_HOME/build-tools/35.0.0"
"$tools/apksigner" verify --verbose --print-certs "$apk" | tee medidas/assinatura.txt
grep -F 'certificate SHA-256 digest: 7fa4d92e0ae6ea5d05cb4e92107d582bf6c81311d6df18c25146fad2fc8a0626' medidas/assinatura.txt
adb shell wm size 1280x720
adb shell wm density 240
adb install "$apk"
adb shell am start -W -n "$app/br.navegador.MainActivity" | tee medidas/inicializacao.txt
sleep 6
adb shell pidof "$app"
adb shell dumpsys meminfo "$app" > medidas/ram-inicial.txt
adb exec-out screencap -p > medidas/tela-inicial.png
# Todos os comandos abaixo atuam apenas no emulador de teste descartável.
dump(){
 adb shell uiautomator dump /sdcard/teste.xml >/dev/null
 adb exec-out cat /sdcard/teste.xml > "medidas/$1.xml"
 adb exec-out screencap -p > "medidas/$1.png"
}
adb shell input keyevent KEYCODE_DPAD_DOWN
sleep 1
adb shell input keyevent KEYCODE_DPAD_DOWN
sleep 1
adb exec-out screencap -p > medidas/botao.png
adb shell input keyevent KEYCODE_DPAD_CENTER
sleep 2
dump adicionar
if grep -q 'Nome do site\|Adicionar atalho' medidas/adicionar.xml; then
 echo 'Diálogo de atalho aberto com o D-pad'
 adb shell input text TesteLocal
 adb shell input keyevent KEYCODE_TAB
 adb shell input text example.org
 sleep 1
 dump preencher
 pos=$(python3 - <<'END'
import re,xml.etree.ElementTree as ET
for e in ET.parse("medidas/preencher.xml").iter("node"):
 if e.get("resource-id")=="android:id/button1" and e.get("text","").lower()=="salvar":
  x,y,X,Y=map(int,re.findall("[0-9]+", e.get("bounds")))
  print((x+X)//2,(y+Y)//2)
  break
END
)
 if [[ -n "$pos" ]];then adb shell input tap $pos; sleep 2; dump salvo; fi
fi
adb shell am force-stop "$app"
adb install -r "$apk"
adb shell am start -W -n "$app/br.navegador.MainActivity" > medidas/reabertura.txt
sleep 7
adb exec-out screencap -p > medidas/reabertura.png
adb shell input keyevent KEYCODE_MENU
sleep 1
adb exec-out screencap -p > medidas/menu.png
adb shell input keyevent KEYCODE_MOVE_END
sleep 1
adb shell input keyevent KEYCODE_DPAD_UP
sleep 1
dump escolha
if grep -q 'Central de atualizações' medidas/escolha.xml; then
 pos=$(python3 - <<'END'
import re,xml.etree.ElementTree as ET
for e in ET.parse("medidas/escolha.xml").iter("node"):
 if e.get("text")=="Central de atualizações":
  x,y,X,Y=map(int,re.findall("[0-9]+", e.get("bounds")))
  print((x+X)//2,(y+Y)//2)
  break
END
)
 if [[ -n "$pos" ]];then
  adb shell input tap $pos
  sleep 5
  dump central
  grep -q 'Nenhuma versão superior' medidas/central.xml && echo 'Canal conferido pelo próprio APK' || true
 fi
fi
adb shell am force-stop "$app"
adb shell am start -W -n "$app/br.navegador.MainActivity" >/dev/null
sleep 4
ffmpeg -hide_banner -loglevel error -f lavfi -i testsrc2=size=640x360:rate=24:duration=12 -an -c:v libx264 -movflags +faststart laboratorio/clip.mp4
ffmpeg -hide_banner -loglevel error -f lavfi -i testsrc2=size=320x180:rate=15:duration=5 -an -c:v libvpx -threads 2 -deadline realtime laboratorio/clip.webm
cat > laboratorio/index.html <<'HTML'
<!doctype html><meta name="viewport" content="width=device-width"><style>
body{background:#123;color:white;margin:0}video{width:100vw;height:100vh;object-fit:contain}button{position:fixed;z-index:10;top:0;left:0;right:0;bottom:0;width:100%;height:100%;font-size:33px}.ad-banner{position:fixed;top:0;left:0;right:0;bottom:0}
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
adb shell dumpsys package "$app" | grep -E "versionCode=|versionName=|targetSdk=" > medidas/pacote.txt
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
  test "$(grep -c "$(sha256sum laboratorio/arquivo.bin | cut -d' ' -f1)" medidas/download.txt)" -eq 2
  echo "Download com hash idêntico ao original"
fi
adb shell pidof "$app"
grep -E 'evento-|popup-recusado|pagina-preservada|arquivo.bin' medidas/http.txt
