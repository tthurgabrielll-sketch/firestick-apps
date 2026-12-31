from pathlib import Path
from playwright.sync_api import sync_playwright
import time,json,os
root=Path(__file__).resolve().parent
nav=(root.parent.parent/'app/src/main/assets/tv-navigation.js').read_text()
with sync_playwright() as p:
 b=p.chromium.launch(executable_path=os.environ.get('CHROMIUM_PATH','/usr/bin/chromium'),headless=True,args=['--no-sandbox','--disable-gpu','--disable-dev-shm-usage','--autoplay-policy=no-user-gesture-required'])
 ctx=b.new_context(viewport={'width':1280,'height':720});ctx.add_init_script(nav)
 content={}
 css='body{background:#141c2a;color:white}button{padding:10px}.overflow-y-auto{overflow:auto;height:400px;width:380px}.group{height:70px;border:1px solid #777;box-sizing:border-box}'
 def route(r):
  url=r.request.url
  if url.endswith('preview.webm'):r.fulfill(path=str(Path(os.environ['REGRESSION_MEDIA'])/'preview.webm'),content_type='video/webm')
  elif url.endswith('movie.webm'):r.fulfill(path=str(Path(os.environ['REGRESSION_MEDIA'])/'movie.webm'),content_type='video/webm')
  elif 'preview.invalid/frame' in url:r.fulfill(content_type='text/html',body='<video src="https://fixture.invalid/preview.webm" autoplay muted width="480" height="270"></video>')
  elif 'fixture.invalid/' in url:r.fulfill(content_type='text/html',body='<html><head><style>'+css+'</style></head><body>'+content['body']+'</body></html>')
  else:r.abort()
 ctx.route('**/*',route)
 def new(html,path):
  content['body']=html;page=ctx.new_page();page.goto('https://fixture.invalid'+path);page.wait_for_timeout(250);return page
 # after explicit watch, instead of movie, a new large preview iframe is inserted within data-player
 page=new('''<button id="watch">Assistir</button><div id="previewWrap" data-player></div><div id="movieWrap" data-player></div><script>
 watch.onclick=()=>{previewWrap.innerHTML='<iframe id="short" src="https://preview.invalid/frame" width="480" height="270"></iframe>';setTimeout(()=>{movieWrap.innerHTML='<video id="movie" src="/movie.webm" width="640" height="360" autoplay></video>'},1000)}
 </script>''','/films')
 page.locator('#watch').click();page.wait_for_timeout(1600)
 print(json.dumps({'test':'3 segundos em iframe separado, filme começa depois','selected_fullscreen':page.evaluate('document.querySelector("[data-tv-screen]")?.id'),'movie_playing':page.evaluate('!movie.paused'),'expected_fullscreen':'movieWrap'}),flush=True)
 assert page.evaluate('document.querySelector("[data-tv-screen]")?.id')=="movieWrap" and page.evaluate("!movie.paused")
 page.close()
 # held down on 1000 channels; actual repeated keydown from browser
 rows=''.join(f'<div role="button" tabindex=0 class="group" id="r{i}">Canal {i}</div>' for i in range(1000))
 page=new('<nav><button id="live">Ao vivo</button></nav><section class="overflow-y-auto">'+rows+'</section>','/live')
 page.locator('#r0').focus()
 start=time.monotonic();n=0
 while time.monotonic()-start<3:
  page.keyboard.down('ArrowDown');n+=1;time.sleep(.025)
 page.keyboard.up('ArrowDown')
 elapsed=time.monotonic()-start
 print(json.dumps({'test':'Ao vivo: tecla para baixo mantida por 3 segundos','keydown_events':n,'seconds':round(elapsed,2),'focused':page.evaluate('document.activeElement.id'),'scrollTop':page.evaluate('document.querySelector("section").scrollTop')},ensure_ascii=False),flush=True)
 assert int(page.evaluate('document.activeElement.id').lstrip('r'))>=50, 'Rolagem mantida não acelerou'
 page.close()
 # dynamic list of channels without recognizable structure, existing CSS includes options or groups?
 page=new('<nav><button id="live">Ao vivo</button></nav><section class="overflow-y-auto"><button id="r1">Canal 1</button><button id="r2">Canal 2</button></section>','/live')
 page.locator('#live').focus();page.keyboard.press('ArrowDown')
 print(json.dumps({'test':'Ao vivo: canais como botões nativos sem classes esperadas','focus':page.evaluate('document.activeElement.id'),'expected':'r1'},ensure_ascii=False),flush=True)
 assert page.evaluate('document.activeElement.id')=="r1"
 page.close()
 b.close()
