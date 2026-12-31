from pathlib import Path
from playwright.sync_api import sync_playwright
import json, time, os
root=Path(__file__).resolve().parent
nav=(root.parent.parent/'app/src/main/assets/tv-navigation.js').read_text()
css="""body{margin:0;color:white;background:#101624;font:18px sans-serif}button{font-size:18px;padding:10px}nav{display:flex;gap:10px} .overflow-y-auto{overflow-y:auto;height:440px;width:360px}.group{height:72px;border:1px solid #566;box-sizing:border-box;padding:12px}.modal{position:fixed;inset:65px 100px;background:#2d4050;padding:20px;z-index:10} video{display:block;background:#111}.player{margin:8px}"""
results=[]
def record(name,result,expected=None):
 out=dict(test=name,result=result,expected=expected,match=(result==expected) if expected is not None else None); results.append(out); print(json.dumps(out,ensure_ascii=False),flush=True)
with sync_playwright() as p:
 browser=p.chromium.launch(executable_path=os.environ.get('CHROMIUM_PATH','/usr/bin/chromium'),headless=True,args=['--no-sandbox','--disable-gpu','--disable-dev-shm-usage','--autoplay-policy=no-user-gesture-required'])
 ctx=browser.new_context(viewport={'width':1280,'height':720})
 ctx.add_init_script(nav)
 active={}
 def route(r):
  url=r.request.url
  if url.endswith('preview.webm'): r.fulfill(path=str(Path(os.environ['REGRESSION_MEDIA'])/'preview.webm'),content_type='video/webm')
  elif url.endswith('movie.webm'): r.fulfill(path=str(Path(os.environ['REGRESSION_MEDIA'])/'movie.webm'),content_type='video/webm')
  elif url=='https://fixture.invalid/empty-frame':r.fulfill(status=200,body='<html><body>Frame local de teste</body></html>',content_type='text/html')
  elif url.startswith('https://fixture.invalid/'):r.fulfill(status=200,body='<html><head><style>'+css+'</style></head><body>'+active['html']+'</body></html>',content_type='text/html')
  else:r.abort()
 ctx.route('**/*',route)
 def new(html,path='/movies'):
  active['html']=html
  page=ctx.new_page()
  page.on('pageerror',lambda err: print('JS ERROR:',err))
  page.goto('https://fixture.invalid'+path)
  page.wait_for_timeout(250)
  return page
 def close(page):page.close()
 def focus(page):return page.evaluate('document.activeElement.id')
 def full(page):return page.evaluate('document.querySelector("[data-tv-screen]")?.id||null')
 # 1: genuine 3 sec preview with an explicit Watch button for a longer video, outside modal
 page=new('<button id="watch">Assistir</button><video id="preview" src="/preview.webm" muted autoplay loop width="480" height="270"></video><video id="movie" src="/movie.webm" width="640" height="360"></video><script>watch.onclick=()=>movie.play()</script>')
 page.wait_for_function('Number.isFinite(preview.duration)&&Number.isFinite(movie.duration)')
 page.locator('#watch').click();page.wait_for_timeout(700)
 record("Filme: prévia silenciosa de 3 s + reprodução de 20 s","fullscreen="+str(full(page)),"fullscreen=movie")
 close(page)
 # 2: manually ask full screen when first video is a preview
 page=new('<video id="preview" src="/preview.webm" width="400" height="220"></video><video id="movie" src="/movie.webm" autoplay width="520" height="290"></video>')
 page.wait_for_function('!movie.paused&&Number.isFinite(preview.duration)')
 record("Tela cheia manual: primeiro vídeo é prévia pausada",page.evaluate('window.__webtvScreen();document.querySelector("[data-tv-screen]")?.id'),"movie")
 close(page)
 # 3: valid play button persists in dialog with actual movie playing; automatic cinema blocked
 page=new('<div class="modal" role="dialog"><button id="watch">Assistir</button><video id="movie" src="/movie.webm" width="640" height="360"></video></div><script>watch.onclick=()=>movie.play()</script>')
 page.wait_for_function('Number.isFinite(movie.duration)')
 page.locator('#watch').click();page.wait_for_timeout(900)
 record("Filme: botão Assistir permanece no diálogo, mesmo após reprodução",{"playing":page.evaluate('!movie.paused'),"fullscreen":full(page)},{"playing":True,"fullscreen":"movie"})
 close(page)
 # 4: different common label, still click leads to real playback
 page=new('<button id="watch">Reproduzir filme</button><video id="movie" src="/movie.webm" width="640" height="360"></video><script>watch.onclick=()=>movie.play()</script>')
 page.locator('#watch').click();page.wait_for_timeout(800)
 record("Filme: ação Reproduzir filme",{"playing":page.evaluate('!movie.paused'),"fullscreen":full(page)},{"playing":True,"fullscreen":"movie"})
 close(page)
 # 5: simulated separate modal without role; real button focus remains previous card
 page=new('<button id="card">Filme</button><script>card.onclick=()=>{let m=document.createElement("div");m.className="modal";m.innerHTML="<button id=watch>Assistir</button><button id=close>Fechar</button>";document.body.append(m)}</script>')
 page.locator('#card').focus();page.keyboard.press('Enter');page.wait_for_timeout(300)
 record("Catálogo: detalhe visual sem role dialog não recebe foco",focus(page),"watch")
 close(page)
 # 6: tv live real video playing
 rows=''.join(f'<div role="button" class="group" tabindex="0" id="r{i}">Canal {i}</div>' for i in range(300))
 left='<aside class="overflow-y-auto"><button class="text-left" id="c1">Notícias</button><button class="text-left" id="c2">Esportes</button></aside>'
 page=new('<nav><button id="live">Ao vivo</button></nav><div style="display:flex">'+left+'<section class="overflow-y-auto">'+rows+'</section><div><button id="watch">Assistir</button><button id="full">Tela cheia</button><video id="movie" src="/movie.webm" width="480" height="270"></video></div></div><script>r0.onclick=()=>movie.play();watch.onclick=()=>movie.play();full.onclick=()=>window.__webtvScreen()</script>','/live')
 page.locator('#r0').focus();page.keyboard.press('Enter');page.wait_for_timeout(650)
 record("Ao vivo: OK em canal inicia reprodução em tela cheia",{"playing":page.evaluate('!movie.paused'),"fullscreen":full(page)},{"playing":True,"fullscreen":"movie"})
 page.evaluate("window.__webtvBack()");page.wait_for_timeout(150)
 for i in range(40):page.keyboard.press('ArrowDown')
 record("Ao vivo: 40 pressões simples, lista de 300 canais",focus(page),"r40");assert page.evaluate('document.querySelector("section").scrollTop')>0
 page.locator('#r40').focus();page.keyboard.press('ArrowLeft');before=focus(page);page.keyboard.press('ArrowRight');record("Ao vivo: troca de coluna mantém canal",{"left":before,"right":focus(page)},{"left":"c1","right":"r40"})
 page.locator('#r40').focus();page.locator('#watch').evaluate('(e)=>e.remove()');page.keyboard.press('ArrowRight')
 record("Ao vivo: direita com botão Tela cheia, sem botão Assistir",focus(page),"full")
 close(page)
 # 7: supported role=option actual fallback incomplete
 page=new('<nav><button id="live">Ao vivo</button></nav><section role="listbox" class="overflow-y-auto"><div role="option" tabindex=0 id="opt0" class="group">Canal A</div><div role="option" tabindex=0 id="opt1" class="group">Canal B</div></section>','/live')
 page.locator('#live').focus();page.keyboard.press('ArrowDown')
 record("Ao vivo: lista role=option, descer do menu",focus(page),"opt0")
 close(page)
 # 8: category left when real button outside guide
 page=new('<nav><button id="live">Ao vivo</button></nav><div style="display:flex"><button id="filter">Filtro</button>'+left+'<section class="overflow-y-auto">'+rows+'</section></div>','/live')
 page.locator('#c1').focus();page.keyboard.press('ArrowLeft')
 record("Ao vivo: seta esquerda da categoria para filtro",focus(page),"filter")
 close(page)
 # 9: topbar typography on plain nav: actual CSS applies only marked elements
 page=new('<header><nav><button id="home">Início</button><button id="live">Ao vivo</button><button id="films">Filmes</button></nav></header>','/live')
 record("Fonte: menu superior sem atributo data-tv-topbar",page.locator('#live').evaluate('e=>getComputedStyle(e).fontSize'),"25px")
 close(page)
 # 10: if central role uses route prefixed, live styles missing
 page=new('<header><nav><button id="live">Ao vivo</button></nav></header><section class="overflow-y-auto"><div role="button" class="group" tabindex=0 id="r0"><span class="text-sm font-semibold" id="name">Canal</span></div><div role="button" class="group" tabindex=0>Outro</div></section>','/tv/ao-vivo')
 record("Ao vivo: URL com prefixo /tv/ao-vivo não ativa fonte",{"live":page.evaluate('document.documentElement.hasAttribute("data-tv-live")'),"font":page.locator('#name').evaluate('e=>getComputedStyle(e).fontSize')},{"live":True,"font":"25px"})
 close(page)
 browser.close()
assert all(r['match'] for r in results if r['match'] is not None), 'Regressão detectada'
