from pathlib import Path
from playwright.sync_api import sync_playwright
import json,time,os
root=Path(__file__).resolve().parent; nav=(root.parent.parent/'app/src/main/assets/tv-navigation.js').read_text(); out=[]
def rec(name,actual,expected):
 d={'name':name,'actual':actual,'expected':expected,'pass':actual==expected};out.append(d);print(json.dumps(d,ensure_ascii=False),flush=True)
with sync_playwright() as p:
 b=p.chromium.launch(executable_path=os.environ.get('CHROMIUM_PATH','/usr/bin/chromium'),headless=True,args=['--no-sandbox','--disable-gpu','--disable-dev-shm-usage','--autoplay-policy=no-user-gesture-required'])
 ctx=b.new_context(viewport={'width':1280,'height':720});ctx.add_init_script(nav);content={}
 css='body{margin:0;background:#142236;color:white}nav{padding:8px}button{padding:15px;font-size:18px}.overflow-y-auto{height:416px;width:340px;overflow:auto}.group{height:69px;padding:12px;box-sizing:border-box;border:1px solid #777}'
 def route(r):
  u=r.request.url
  if u.endswith('movie.webm'):r.fulfill(path=str(Path(os.environ['REGRESSION_MEDIA'])/'movie.webm'),content_type='video/webm')
  elif u.endswith('bad.webm'):r.abort()
  elif u.startswith('https://fixture.invalid/'):r.fulfill(content_type='text/html',body='<html><head><style>'+css+'</style></head><body>'+content['html']+'</body></html>')
  else:r.abort()
 ctx.route('**/*',route)
 def page(html,path='/live'):
  content['html']=html;t=ctx.new_page();t.goto('https://fixture.invalid'+path);t.wait_for_timeout(150);return t
 def focus(t):return t.evaluate('document.activeElement.id')
 rows=''.join(f'<div class="group" role="button" tabindex="0" id="r{i}">Canal {i}</div>' for i in range(100))
 t=page('<nav><button id="live">Ao vivo</button></nav><div style="display:flex"><aside class="overflow-y-auto" style="width:220px"><button id="c1" class="text-left">Categoria 1</button></aside><section class="overflow-y-auto">'+rows+'</section><div style="width:450px"><button id="watch">Assistir</button><video id="movie" width="420" height="240"></video></div></div>')
 t.locator('#r40').focus();t.keyboard.press('ArrowRight');fromRow=focus(t);t.keyboard.press('ArrowLeft')
 rec('Ao vivo: voltar do botão Assistir à mesma linha',{'playerFocus':fromRow,'returnFocus':focus(t)},{'playerFocus':'watch','returnFocus':'r40'});t.close()
 # category selection may reset scroll before selection, no actual category change
 t=page('<nav><button id="live">Ao vivo</button></nav><div style="display:flex"><aside class="overflow-y-auto" style="width:220px"><button id="c1" class="text-left" aria-pressed="true">Todos</button></aside><section class="overflow-y-auto">'+rows+'</section></div>')
 t.locator('#r65').focus();prior=t.evaluate('document.querySelector("section").scrollTop');t.keyboard.press('ArrowLeft');t.keyboard.press('Enter');t.keyboard.press('ArrowRight')
 rec('Ao vivo: selecionar categoria já ativa não deveria perder canal',{'focus':focus(t),'scroll':t.evaluate('document.querySelector("section").scrollTop')},{'focus':'r65','scroll':prior});t.close()
 # Failure of video resource after Watch, app has no added recovery control.
 t=page('<button id="watch">Assistir</button><video id="movie" width="640" height="360"></video><script>watch.onclick=()=>{movie.src="/bad.webm";movie.play().catch(()=>{})}</script>','/films')
 t.locator('#watch').click();t.wait_for_function('movie.error!==null')
 rec('Filme: vídeo com erro de rede, aparece ação de recuperação do app',{'mediaError':t.evaluate('movie.error!==null'),'recovery':t.locator('button').count()>1},{'mediaError':True,'recovery':True});t.close()
 # Confirm the basic case preserves selection when opening/closing fullscreen (stable button, no navigation)
 t=page('<button id="watch">Assistir</button><div id="player" data-player><video id="movie" src="/movie.webm" width="640" height="360"></video></div><script>watch.onclick=()=>movie.play()</script>','/films')
 t.locator('#watch').focus();t.keyboard.press('Enter');t.wait_for_function('document.querySelector("[data-tv-screen]")');t.evaluate('window.__webtvBack()')
 rec('Filme: botão físico Voltar, player simples e controle estável',{'fullscreen':bool(t.evaluate('document.querySelector("[data-tv-screen]")')),'focus':focus(t)},{'fullscreen':False,'focus':'watch'});t.close()
 # Test filter selection via standard input is preserved
 t=page('<input id="query" value="Canal"><button id="search">Pesquisar</button>','/search')
 t.locator('#query').focus();t.evaluate('query.setSelectionRange(5,5)');t.keyboard.press('ArrowLeft')
 rec('Busca: seta esquerda movimenta cursor de texto',{'focus':focus(t),'position':t.evaluate('query.selectionStart')},{'focus':'query','position':4});t.close()
 b.close()
assert all(r['pass'] for r in out), 'Regressão detectada'
