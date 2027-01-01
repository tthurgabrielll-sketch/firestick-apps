import http.server, threading, subprocess, time, pathlib, json, os
from urllib.parse import urlsplit

OUT=pathlib.Path("audit-results"); OUT.mkdir(exist_ok=True)
events=[]; lock=threading.Lock()
base="http://10.0.2.2:8765"
fixture="""<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1"><style>body{background:#162333;color:white;font:26px sans-serif} .adsbygoogle {display:block;width:320px;height:40px;background:red}.ad-container{background:green;height:80px}</style><h1>Internet: test page</h1><div class=adsbygoogle id=ad>Test advertisement</div><div class=ad-container id=player>Legitimate player container</div><script>
const hit=(s)=>fetch('/event/'+s,{cache:'no-store'}).catch(()=>{});
setTimeout(()=>{hit('fixture-ready');hit(getComputedStyle(document.querySelector('#ad')).display==='none'?'cosmetic-hidden':'cosmetic-visible');hit(getComputedStyle(document.querySelector('#player')).display!=='none'?'player-visible':'player-hidden');window.open('/popup-attempt','_blank');hit('popup-requested');},700);
setTimeout(()=>{hit('redirect-requested');setTimeout(()=>location.assign('http://127.0.0.1:8765/redirect-attempt'),200)},1500);
</script>"""
player="""<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1"><style>body{margin:0;background:#111;color:white} video{position:absolute;inset:0;width:100%;height:100%;object-fit:contain} button{position:absolute;left:10%;top:20%;width:80%;height:60%;font:30px sans-serif;z-index:2;background:#224466;color:white}</style><video id=v src=/clip.mp4 controls playsinline preload=auto></video><button id=b>PLAY: controlled original test video</button><script>
const hit=s=>fetch('/event/'+s,{cache:'no-store'}).catch(()=>{});let done=false;
v.addEventListener('loadedmetadata',()=>hit('video-metadata'));
v.addEventListener('playing',()=>hit('video-playing'));
v.addEventListener('timeupdate',()=>{if(!done&&v.currentTime>0.6){done=true;hit('video-progress');}});
v.addEventListener('ended',()=>hit('video-ended'));
v.addEventListener('error',()=>hit('video-error'));
document.addEventListener('fullscreenchange',()=>hit(document.fullscreenElement?'fullscreen-enter':'fullscreen-exit'));
b.onclick=()=>{hit('user-click');b.style.display='none';v.play().then(()=>hit('play-resolved')).catch(()=>hit('play-rejected'));try{if(v.requestFullscreen)v.requestFullscreen().catch(()=>hit('fullscreen-rejected'));else if(v.webkitRequestFullscreen)v.webkitRequestFullscreen();}catch(e){hit('fullscreen-exception');}};
hit('player-ready');
</script>"""
class Handler(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        p=urlsplit(self.path).path
        with lock: events.append(p)
        if p=="/clip.mp4":
            data=pathlib.Path("audit-clip.mp4").read_bytes()
            start=0; end=len(data)-1; status=200
            rg=self.headers.get("Range")
            if rg and rg.startswith("bytes="):
                v=rg[6:].split("-");start=int(v[0] or 0);end=min(int(v[1]) if len(v)>1 and v[1] else end,end);status=206
                if start>end:self.send_error(416);return
            self.send_response(status);self.send_header("Content-Type","video/mp4");self.send_header("Accept-Ranges","bytes")
            if status==206:self.send_header("Content-Range",f"bytes {start}-{end}/{len(data)}")
            payload=data[start:end+1];self.send_header("Content-Length",str(len(payload)));self.end_headers()
            try:self.wfile.write(payload)
            except (BrokenPipeError,ConnectionResetError):pass
            return
        data=(fixture if p=="/fixture" else player if p=="/player" else "OK").encode()
        self.send_response(200);self.send_header("Content-Type","text/html; charset=utf-8");self.send_header("Cache-Control","no-store");self.send_header("Content-Length",str(len(data)));self.end_headers()
        try:self.wfile.write(data)
        except (BrokenPipeError,ConnectionResetError):pass
    def log_message(self,*args):pass
def adb(*args,check=True):
    return subprocess.run(["adb",*args],capture_output=True,text=True,check=check,timeout=35)
def open_url(url):
    result=adb("shell","am","start","-W","-n","com.firetv.internet/.MainActivity","-a","com.firetv.central.OPEN","--es","query",url)
    print(result.stdout,flush=True)
def wait_event(event,secs):
    for _ in range(secs*2):
        with lock:
            if event in events:return True
        time.sleep(.5)
    return False
def snap(name):
    with (OUT/(name+".png")).open("wb") as f:subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=False,timeout=15)
    adb("shell","uiautomator","dump","/sdcard/"+name+".xml",check=False)
    adb("pull","/sdcard/"+name+".xml",str(OUT/(name+".xml")),check=False)
server=http.server.ThreadingHTTPServer(("0.0.0.0",8765),Handler)
threading.Thread(target=server.serve_forever,daemon=True).start()
adb("reverse","tcp:8765","tcp:8765")
adb("shell","wm","size","1280x720",check=False);adb("shell","wm","density","160",check=False)
adb("shell","input","keyevent","82",check=False)
adb("install","-r","Internet-104.apk")
open_url("http://10.0.2.2:8765/fixture")
time.sleep(2)
adb("install","-r","Internet-105.apk")
assert "versionCode=105" in adb("shell","dumpsys","package","com.firetv.internet").stdout
with lock: events.clear()
report={}
try:
    open_url(base+"/fixture")
    report["fixture_loaded"]=wait_event("/event/fixture-ready",30)
    time.sleep(4)
    with lock:
        report["cosmetic_ad_hidden"]="/event/cosmetic-hidden" in events
        report["legitimate_player_container_visible"]="/event/player-visible" in events
        report["popup_attempt_blocked"]="/event/popup-requested" in events and "/popup-attempt" not in events
        report["automatic_redirect_blocked"]="/event/redirect-requested" in events and "/redirect-attempt" not in events
    snap("fixture")
    open_url(base+"/player")
    report["player_loaded"]=wait_event("/event/player-ready",25)
    adb("shell","input","keyevent","23",check=False)
    report["dpad_click"]=wait_event("/event/user-click",5)
    report["playback_progress"]=wait_event("/event/video-progress",15)
    report["fullscreen_entered"]=wait_event("/event/fullscreen-enter",3)
    snap("player")
    adb("shell","input","keyevent","4",check=False);time.sleep(1)
    open_url("https://www.youtube.com/")
    time.sleep(22)
    snap("youtube")
    xml=(OUT/"youtube.xml").read_text(errors="ignore") if (OUT/"youtube.xml").exists() else ""
    report["youtube_page_inspection"]="accessibility text saved; verify screenshot, no media played" if xml else "no accessibility dump; screenshot only"
    report["youtube_webview_text_present"]=any(x in xml.lower() for x in ["youtube","shorts","pesquisar","search"])
    # The first public YouTube upload is a short spoken clip, not a music video.
    # Observe the player UI only; do not infer playback from HTTP success.
    open_url("https://www.youtube.com/watch?v=jNQXAC9IVRw")
    time.sleep(20)
    snap("youtube-watch-before")
    adb("shell","input","keyevent","23",check=False)
    time.sleep(3)
    snap("youtube-watch-after-click")
    time.sleep(7)
    snap("youtube-watch-after-wait")
    import re
    for label in ["youtube-watch-before","youtube-watch-after-click","youtube-watch-after-wait"]:
        file=OUT/(label+".xml")
        xml=file.read_text(errors="ignore") if file.exists() else ""
        report[label]={"account_verification_required": bool(re.search(r"(?i)confirm you.re not a bot|sign in to confirm|confirme que voc",xml)), "player_pause_control":bool(re.search(r'(?i)(?:text|content-desc)="[^"]*(?:pause|pausar)[^"]*"',xml)), "time_labels":re.findall(r'\b\d{1,2}:\d{2}\b',xml), "title_visible":"me at the zoo" in xml.lower(), "explicit_error":bool(re.search(r'(?i)(video unavailable|an error occurred|vídeo indisponível|ocorreu um erro)',xml))}
    (OUT/"media-metrics.txt").write_text(adb("shell","dumpsys","media.metrics",check=False).stdout)
finally:
    with lock:report["events"]=list(events)
    (OUT/"report.json").write_text(json.dumps(report,ensure_ascii=False,indent=2))
    log=adb("logcat","-d","-t","1200",check=False).stdout
    (OUT/"logcat.txt").write_text(log)
    print(json.dumps(report,ensure_ascii=False,indent=2),flush=True)
