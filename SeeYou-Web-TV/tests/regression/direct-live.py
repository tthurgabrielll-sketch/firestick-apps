from pathlib import Path
from playwright.sync_api import sync_playwright
import json,os
root=Path(__file__).resolve().parent
nav=(root.parent.parent/'app/src/main/assets/tv-navigation.js').read_text();n=0
def check(name,ok):
 global n
 print(json.dumps({'test':name,'pass':bool(ok)},ensure_ascii=False),flush=True);assert ok,name;n+=1
with sync_playwright() as p:
 b=p.chromium.launch(executable_path=os.environ.get('CHROMIUM_PATH','/usr/bin/chromium'),headless=True,args=['--no-sandbox','--disable-gpu','--disable-dev-shm-usage','--autoplay-policy=no-user-gesture-required'])
 css='body{margin:0;background:#172439;color:white;font:18px sans-serif}button,a{padding:15px}a{color:white;display:inline-block}.modal{position:fixed;inset:80px 140px;z-index:10;background:#394f64;padding:20px}.group{height:65px;border:1px solid #555;padding:10px;box-sizing:border-box}.overflow-y-auto{height:420px;overflow:auto;width:390px}video{display:block}'
 data={}
 def route(r):
  u=r.request.url
  if u.endswith('.webm'):r.fulfill(path=str(Path(os.environ['REGRESSION_MEDIA'])/'movie.webm'),content_type='video/webm')
  elif 'fixture.invalid/' in u:
   path=u.split('fixture.invalid',1)[1].split('?',1)[0];body=data.get(path,data.get('default',''))
   r.fulfill(content_type='text/html',body='<html><head><meta charset="UTF-8"><style>'+css+'</style></head><body>'+body+'</body></html>')
  else:r.abort()
 def context(live=False):
  c=b.new_context(viewport={'width':1280,'height':720});c.add_init_script(('window.__seeyouLiveOnly=true;\n' if live else '')+nav);c.route('**/*',route);return c
 c=context();t=c.new_page();t.on('pageerror',lambda e: print('JS ERROR',e));data['/movies']='''<nav><button>Filmes</button></nav><div style="height:850px"></div><button data-movie-id="42" id="title">Meu filme</button><script>title.onclick=()=>{document.body.insertAdjacentHTML('beforeend','<div class="modal" role="dialog"><a id="direct" href="/watch/42">Assistir</a><button>Fechar</button></div>')}</script>''';data['/watch/42']='''<button id="play">Assistir</button><video id="v" src="/movie.webm" width="640" height="360"></video><script>play.onclick=()=>v.play()</script>'''
 t.goto('https://fixture.invalid/movies');t.locator('#title').focus();t.keyboard.press('Enter');t.wait_for_url('**/watch/42');check('Título usa link real do site para página do player',t.url.endswith('/watch/42'));check('Página aguarda Play explícito',t.evaluate('v.paused'))
 t.locator('#play').click();t.wait_for_selector('[data-tv-screen]');check('Play abre tela cheia',True);t.evaluate('window.__webtvBack()');t.go_back();t.wait_for_timeout(500);check('Voltar ao catálogo restaura o título',t.evaluate('document.activeElement.id')=='title');t.close()
 data['/series']='''<nav><button>Séries</button></nav><button data-series-id="77" id="series">Minha série</button><script>series.onclick=()=>{document.body.insertAdjacentHTML('beforeend','<div id="detail" role="dialog" class="modal"><button id="eps">Episódios</button><button id="watch">Assistir</button><button id="close">Fechar</button></div>');eps.onclick=()=>{eps.remove();watch.remove();detail.insertAdjacentHTML('afterbegin','<button id="ep2" data-episode="2">Episódio 2</button><button data-episode="3">Episódio 3</button><video id="v" width="540" height="300" src="/movie.webm"></video>');ep2.onclick=()=>v.play()};document.getElementById("close").onclick=()=>detail.remove()}</script>'''
 t=c.new_page();t.goto('https://fixture.invalid/series');t.locator('#series').click();t.wait_for_selector('#ep2');t.wait_for_timeout(100);check('Série abre escolha de episódios diretamente',t.evaluate('document.activeElement.id')=='ep2');check('Detalhes ocupam a tela sem reproduzir antes da escolha',t.evaluate('!!document.querySelector("[data-tv-detail]")&&v.paused'));t.keyboard.press('Enter');t.wait_for_selector('[data-tv-screen]');check('Episódio escolhido abre em tela cheia',True);t.close()
 data['/movies']='''<button data-movie-id="42" id="card">Filme</button><script>card.onclick=()=>{document.body.insertAdjacentHTML('beforeend','<div id="panel" role="dialog" class="modal"><button id="watch">Assistir</button><button id="close">Fechar</button><video id="v" width="640" height="360" src="/movie.webm"></video></div>');watch.onclick=()=>v.play();document.getElementById("close").onclick=()=>panel.remove()}</script>'''
 t=c.new_page();t.goto('https://fixture.invalid/movies');t.locator('#card').click();t.wait_for_selector('[data-tv-detail]');check('Sem URL oferecida, detalhes originais expandem sem nova janela extra',t.evaluate('v.paused'));t.evaluate('window.__webtvBack()');t.wait_for_timeout(200);check('Voltar fecha o painel e recupera o título',t.evaluate('!document.getElementById("panel")&&document.activeElement.id==="card"'));t.close();c.close()
 # Standalone lives in its own injected mode with an actual existing nav click, not a guessed URL.
 rows=''.join(f'<div class="group" role="button" tabindex="0" id="r{i}">Canal {i}</div>' for i in range(1600))
 data['/']='''<nav><button id="home">Início</button><button id="movies">Filmes</button><button id="live">Ao vivo</button><button id="settings">Configurações</button></nav><main id="main"><button>Catálogo</button></main><script>live.onclick=()=>{history.pushState({},'', '/tv/ao-vivo');main.innerHTML='<section class="overflow-y-auto" id="guide">'''+rows+'''</section><video id="v" width="550" height="310" src="/movie.webm"></video>';r0.onclick=()=>v.play()}</script>'''
 c=context(True);t=c.new_page();t.on('pageerror',lambda e: print('JS ERROR',e));t.goto('https://fixture.invalid/');t.wait_for_url('**/tv/ao-vivo');t.wait_for_function('document.activeElement.id==="r0"');check('App Ao Vivo abre seção real automaticamente e foca o primeiro canal',True);check('Abas de catálogo ocultas, configurações preservadas',not t.locator('#movies').is_visible() and not t.locator('#home').is_visible() and t.locator('#settings').is_visible());t.keyboard.down('ArrowDown');t.wait_for_timeout(3000);t.keyboard.up('ArrowDown');r=t.evaluate('Number(document.activeElement.id.slice(1))');check('Ao Vivo rola lista de 1600 canais com pressão única',r>=100);print('Ao Vivo: posição em 3 s:',r,flush=True);t.locator('#r0').focus();t.keyboard.press('Enter');t.wait_for_selector('[data-tv-screen]');check('Ao Vivo: confirmação reproduz canal em tela cheia',True);t.evaluate('window.__webtvBack()');check('Ao Vivo: Voltar recupera canal',t.evaluate('document.activeElement.id')=='r0');t.close();c.close()
 # Already on observed route: never click catalog navigation, no need to visit home.
 data['/tv/ao-vivo']='<nav><button>Início</button><button>Ao vivo</button></nav><section class="overflow-y-auto">'+rows+'</section>'
 c=context(True);t=c.new_page();t.goto('https://fixture.invalid/tv/ao-vivo');t.wait_for_function('document.activeElement.id==="r0"');check('Rota Ao Vivo conhecida abre direto na lista',True);t.close();c.close();b.close()
print('PASS',n,'direct playback and standalone live checks',flush=True)
