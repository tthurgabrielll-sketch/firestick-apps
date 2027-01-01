import struct, http.server, threading, subprocess, time, pathlib, json, os, re, xml.etree.ElementTree as ET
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
function fullEvent(){hit((document.fullscreenElement||document.webkitFullscreenElement)?'fullscreen-enter':'fullscreen-exit');} document.addEventListener('fullscreenchange',fullEvent);document.addEventListener('webkitfullscreenchange',fullEvent);
b.onclick=()=>{hit('user-click');b.style.display='none';v.play().then(()=>hit('play-resolved')).catch(()=>hit('play-rejected'));try{if(v.requestFullscreen)v.requestFullscreen().catch(()=>hit('fullscreen-rejected'));else if(v.webkitRequestFullscreen)v.webkitRequestFullscreen();else if(v.webkitRequestFullScreen)v.webkitRequestFullScreen();}catch(e){hit('fullscreen-exception');}};
hit('player-ready');
</script>"""
# A cropped, transformed ancestor and a 4:3 player with a 16:9 clip.
inline="""<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1">
<style>body{margin:0;background:#111}main{transform:translateZ(0);overflow:hidden;width:45vw;height:60vh;margin:20vh auto;position:relative}
video,iframe{display:block;width:100%;height:100%;border:0;object-fit:cover}</style>
<main><video id=v src=/clip.mp4 playsinline preload=auto loop></video></main>
<script>
const hit=s=>fetch('/event/'+s,{cache:'no-store'}).catch(()=>{});
const v0=document.querySelector('video,iframe'),frame=v0.tagName==='IFRAME',kind=frame?'embed':'inline';
let wasOpen=false,progress=false;
if(!frame){
 v0.onclick=()=>{if(v0.paused)v0.play().catch(()=>hit('inline-play-failed'));};
 v0.addEventListener('timeupdate',()=>{
   if(!progress&&v0.currentTime>0.3){progress=true;hit('inline-progress');hit(getComputedStyle(v0).objectFit==='contain'?'inline-contain':'inline-crop');}
 });
}
let sent=false;
const timer=setInterval(()=>{
 if(!sent&&typeof window.__internetVideo==='function'){hit(kind+'-ready');sent=true;}
 const open=document.documentElement.hasAttribute('data-internet-tv-open');
 if(open===wasOpen)return;
 const r=v0.getBoundingClientRect();
 if(open){
   if(Math.abs(r.width-innerWidth)<3&&Math.abs(r.height-innerHeight)<3&&Math.abs(r.left)<2&&Math.abs(r.top)<2){
     wasOpen=true;hit(kind+'-full');
     if(!frame&&v0===document.querySelector('video')&&getComputedStyle(v0).objectFit==='contain'&&!v0.paused)hit('original-playing');
   }
 }else{
   if(r.width<innerWidth*.7&&r.height<innerHeight*.7&&getComputedStyle(document.querySelector('main')).transform!=='none')hit(kind+'-restored');
   clearInterval(timer);
 }
},100);
</script>"""
embed=inline.replace('<video id=v src=/clip.mp4 playsinline preload=auto loop></video>','<iframe src="http://127.0.0.1:8765/inside"></iframe>')
inside="""<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1"><style>
body{margin:0;background:#111}video{width:100vw;height:100vh;object-fit:contain}</style>
<video id=v playsinline loop preload=auto src=/clip.mp4></video><script>
v.onclick=()=>v.play();v.addEventListener('playing',()=>fetch('/event/inner-playing'));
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
        data={"/fixture":fixture,"/player":player,"/inline":inline,"/embed":embed,"/inside":inside}.get(p,"OK").encode()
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
def picture(name):
    # Android API 30 screencap header, RGBA/RGBX/BGRA. Look for the colored test pattern, not the pointer.
    for attempt in range(4):
        raw=subprocess.run(["adb","exec-out","screencap"],capture_output=True,timeout=15,check=True).stdout
        w,h,fmt=struct.unpack_from("<III",raw)
        offset=len(raw)-w*h*4
        if fmt not in (1,2,5) or offset not in (12,16):
            raise RuntimeError("Unexpected frame format "+str((w,h,fmt,offset)))
        samples=[raw[i:i+3] for i in range(offset,len(raw),4*23)]
        ratio=sum(max(px)-min(px)>42 and max(px)>95 for px in samples)/len(samples)
        report[name+"_color_ratio"]=round(ratio,3)
        if ratio>.20:return True
        time.sleep(.4)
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
# Only the disposable emulator: acknowledge the system first-use immersive tutorial.
adb("shell","settings","put","secure","immersive_mode_confirmations","confirmed",check=False)
adb("install","-r",os.environ.get("AUDIT_APK","Internet-106.apk"))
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
    time.sleep(1)
    snap("player-before")
    try:
        root=ET.parse(OUT/"player-before.xml")
        for node in root.iter("node"):
            if node.get("package")=="com.android.systemui" and node.get("text")=="GOT IT":
                xy=[int(n) for n in re.findall(r"\d+",node.get("bounds",""))]
                if len(xy)==4:adb("shell","input","tap",str((xy[0]+xy[2])//2),str((xy[1]+xy[3])//2));time.sleep(1)
    except (FileNotFoundError,ET.ParseError):pass
    adb("shell","input","keyevent","23",check=False)
    report["dpad_click"]=wait_event("/event/user-click",5)
    report["playback_progress"]=wait_event("/event/video-progress",15)
    report["fullscreen_entered"]=wait_event("/event/fullscreen-enter",3)
    report["native_picture"]=picture("native")
    snap("player")
    adb("shell","input","keyevent","4",check=False)
    report["native_exit"]=wait_event("/event/fullscreen-exit",5)
    for kind in ("inline","embed"):
        open_url(base+"/"+kind)
        report[kind+"_loaded"]=wait_event("/event/"+kind+"-ready",15)
        if kind=="embed":report["frame_loaded"]=wait_event("/inside",8)
        time.sleep(1)
        adb("shell","input","keyevent","23")
        report[kind+"_played"]=wait_event("/event/"+("inner-playing" if kind=="embed" else "inline-progress"),10)
        if kind=="inline":report["inline_not_cropped"]=wait_event("/event/inline-contain",3)
        time.sleep(.55)
        adb("shell","input","keyevent","23","23")
        report[kind+"_full"]=wait_event("/event/"+kind+"-full",6)
        if kind=="inline":report["same_player"]=wait_event("/event/original-playing",3)
        report[kind+"_picture"]=picture(kind)
        snap(kind)
        adb("shell","input","keyevent","4")
        report[kind+"_restored"]=wait_event("/event/"+kind+"-restored",5)
    if os.environ.get("OFFLINE_ONLY")=="1":
        pass
    else:
        open_url("https://www.youtube.com/")
        time.sleep(22)
        snap("youtube")
        xml=(OUT/"youtube.xml").read_text(errors="ignore") if (OUT/"youtube.xml").exists() else ""
        report["youtube_webview_text_present"]=any(x in xml.lower() for x in ["youtube","shorts","pesquisar","search"])

finally:
    with lock:report["events"]=list(events)
    (OUT/"report.json").write_text(json.dumps(report,ensure_ascii=False,indent=2))
    log=adb("logcat","-d","-t","1200",check=False).stdout
    (OUT/"logcat.txt").write_text(log)
    print(json.dumps(report,ensure_ascii=False,indent=2),flush=True)

required=["fixture_loaded","cosmetic_ad_hidden","legitimate_player_container_visible","popup_attempt_blocked","automatic_redirect_blocked","player_loaded","dpad_click","playback_progress","fullscreen_entered"]
required+=["native_picture","native_exit","inline_not_cropped","same_player","frame_loaded"]
required+=[kind+"_"+k for kind in ("inline","embed") for k in ("loaded","played","full","picture","restored")]
if not all(report.get(k) is True for k in required):raise SystemExit("Device audit failed: "+str([k for k in required if not report.get(k)]))
