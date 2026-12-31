import os,pathlib,subprocess,threading,http.server,functools
from playwright.sync_api import sync_playwright
folder=pathlib.Path('out/stream')
folder.mkdir(parents=True,exist_ok=True)
for file,url in [('hls.js','hls.js@1.5.18/dist/hls.min.js'),('dash.js','dashjs@4.7.4/dist/dash.all.min.js')]:
 if not (folder/file).exists():
  subprocess.run(['curl','-fsSL','https://cdn.jsdelivr.net/npm/'+url,'-o',str(folder/file)],check=True)
subprocess.run('ffmpeg -loglevel error -y -f lavfi -i testsrc2=size=1280x720:rate=24 -t 8 -c:v libx264 -preset ultrafast -g 48 -f dash -seg_duration 2 -hls_playlist 1 demo.mpd'.split(),cwd=folder,check=True)
server=http.server.ThreadingHTTPServer(('127.0.0.1',0),functools.partial(http.server.SimpleHTTPRequestHandler,directory=str(folder)))
threading.Thread(target=server.serve_forever,daemon=True).start()
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path=os.environ.get('CHROME','/usr/bin/chromium'),args=['--no-sandbox'])
 for name,setup in [('hls','window.h=new Hls();h.loadSource("master.m3u8");h.attachMedia(v)'),('dash','window.d=dashjs.MediaPlayer().create();d.initialize(v,"demo.mpd",false)')]:
  p=b.new_page()
  p.goto('http://127.0.0.1:%d/'%server.server_port)
  p.set_content('<video muted width=640 height=360></video>')
  p.add_script_tag(url='/'+name+'.js')
  p.evaluate(pathlib.Path('assets/player.js').read_text())
  p.evaluate('window.v=document.querySelector("video");'+setup+';void 0')
  p.locator('video').dblclick()
  p.wait_for_function('document.fullscreenElement && window.__tvPlaying() && v.currentTime>2.2',timeout=12000)
  assert p.evaluate('v.videoWidth===1280 && v.videoHeight===720 && getComputedStyle(v).objectFit==="contain"')
  print(name,'720p OK')
  p.close()
 b.close()
server.shutdown()
