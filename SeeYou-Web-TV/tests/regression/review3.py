from pathlib import Path
from playwright.sync_api import sync_playwright
import json,time,os
root=Path(__file__).resolve().parent
nav=(root.parent.parent/'app/src/main/assets/tv-navigation.js').read_text()
reports=[]
def rec(name,actual,expected):
 d={'name':name,'actual':actual,'expected':expected,'pass':actual==expected};reports.append(d);print(json.dumps(d,ensure_ascii=False),flush=True)
with sync_playwright() as p:
 browser=p.chromium.launch(executable_path=os.environ.get('CHROMIUM_PATH','/usr/bin/chromium'),headless=True,args=['--no-sandbox','--disable-gpu','--disable-dev-shm-usage','--autoplay-policy=no-user-gesture-required'])
 ctx=browser.new_context(viewport={'width':1280,'height':720});ctx.add_init_script(nav)
 layout={}
 css="""body{margin:0;background:#162032;color:white;font:18px sans-serif}button{padding:12px;font-size:18px}header,nav{display:flex;gap:10px;padding:5px} .overflow-y-auto{overflow-y:auto;height:440px;width:350px}.group{height:70px;border:1px solid #667;box-sizing:border-box;padding:10px}.modal{position:fixed;inset:100px 200px;background:#345;padding:20px;z-index:99}.modal[hidden]{display:none}video{display:block}"""
 def route(r):
  u=r.request.url
  if u.endswith('preview.webm'):r.fulfill(path=str(Path(os.environ['REGRESSION_MEDIA'])/'preview.webm'),content_type='video/webm')
  elif u.endswith('movie.webm'):r.fulfill(path=str(Path(os.environ['REGRESSION_MEDIA'])/'movie.webm'),content_type='video/webm')
  elif u.startswith('https://fixture.invalid/'):r.fulfill(content_type='text/html',body='<html><head><style>'+css+'</style></head><body>'+layout['html']+'</body></html>')
  else:r.abort()
 ctx.route('**/*',route)
 def page(html,path='/series'):
  layout['html']=html
  t=ctx.new_page();t.goto('https://fixture.invalid'+path);t.wait_for_timeout(150);return t
 def focus(t):return t.evaluate('document.activeElement.id')
 def full(t):return t.evaluate('document.querySelector("[data-tv-screen]")?.id||null')
 # Episodes chosen by real numbered episode controls, not by an extra Assistir button.
 t=page('<button data-episode id="ep1">Episódio 1</button><video id="movie" src="/movie.webm" width="640" height="360"></video><script>ep1.onclick=()=>movie.play()</script>')
 t.locator('#ep1').focus();t.keyboard.press('Enter');t.wait_for_timeout(600)
 rec('Série: OK no episódio inicia vídeo e tela cheia',{'playing':t.evaluate('!movie.paused'),'fullscreen':full(t)},{'playing':True,'fullscreen':'movie'});t.close()
 # User selects watch, then actual site redirects to a non-media track selection; episode button clears intent
 t=page('<button id="watch">Assistir</button><button id="ep1" data-episode>Episódio 1</button><video id="movie" src="/movie.webm" width="640" height="360"></video><script>ep1.onclick=()=>movie.play()</script>')
 t.locator('#watch').click();t.locator('#ep1').click();t.wait_for_timeout(600)
 rec('Série: Assistir > escolher episódio > vídeo',{'playing':t.evaluate('!movie.paused'),'fullscreen':full(t)},{'playing':True,'fullscreen':'movie'});t.close()
 # Explicit button play click opens native modal already in DOM but hidden. Enter should target modal.
 t=page('<button id="card">Filme</button><div class="modal" role="dialog" hidden id="details"><button id="watch">Assistir</button><button id="close">Fechar</button></div><script>window.opens=0;window.plays=0;card.onclick=()=>{opens++;details.hidden=false};watch.onclick=()=>plays++;close.onclick=()=>details.hidden=true</script>')
 t.locator('#card').focus();t.keyboard.press('Enter');t.wait_for_timeout(200);after=focus(t);t.keyboard.press('Enter');t.wait_for_timeout(150)
 rec('Detalhes pré-montados: segundo OK deve iniciar o filme, não reabrir detalhes',{'focus_after_open':after,'open_count':t.evaluate('opens'),'plays':t.evaluate('plays')},{'focus_after_open':'watch','open_count':1,'plays':1});t.close()
 # Modal button label richer than exact whitelist.
 t=page('<button id="card">Filme</button><div role="dialog" class="modal" id="details"><button id="close" aria-label="Fechar detalhes">X</button><button id="watch">Assistir</button></div><script>document.getElementById("close").onclick=()=>details.remove()</script>')
 rec('Voltar: diálogo com acessibilidade "Fechar detalhes"',{'handled':t.evaluate('window.__webtvBack()'),'closed':t.evaluate('!document.getElementById("details")')},{'handled':True,'closed':True});t.close()
 # play-pause chooses first visible video instead of actual playing movie
 t=page('<video id="preview" src="/preview.webm" width="240" height="140"></video><video id="movie" src="/movie.webm" width="640" height="360" autoplay></video>')
 t.wait_for_function('!movie.paused&&Number.isFinite(preview.duration)');t.evaluate('window.__webtvPlayPause()');t.wait_for_timeout(200)
 rec('Play/Pause: deve pausar filme, não iniciar prévia',{'moviePaused':t.evaluate('movie.paused'),'previewPaused':t.evaluate('preview.paused')},{'moviePaused':True,'previewPaused':True});t.close()
 # Play/Pause on audio and video works when only one
 t=page('<video id="movie" src="/movie.webm" width="640" height="360" autoplay></video>')
 t.wait_for_function('!movie.paused');t.evaluate('window.__webtvPlayPause()');t.wait_for_timeout(100)
 rec('Play/Pause: vídeo único',t.evaluate('movie.paused'),True);t.close()
 # Return from a fullscreen video where originating control is removed, catalog rebuilt
 t=page('<button id="watch">Assistir</button><div data-player id="player"><video id="movie" src="/movie.webm" width="640" height="360"></video></div><script>watch.onclick=()=>{watch.remove();movie.play();}</script>')
 t.locator('#watch').focus();t.keyboard.press('Enter');t.wait_for_timeout(500)
 t.evaluate('document.body.insertAdjacentHTML("afterbegin","<button id=watchAgain>Assistir</button>");')
 before=full(t);t.evaluate('window.__webtvBack()');t.wait_for_timeout(150)
 rec('Voltar do player: restauração se controle original foi recriado',{'fullscreenBefore':before,'fullscreenAfter':full(t),'focus':focus(t)},{'fullscreenBefore':'player','fullscreenAfter':None,'focus':'watchAgain'});t.close()
 # Navigation after reactive rerender of live rows while focused.
 rows=''.join(f'<div class="group" role="button" tabindex=0 id="r{i}">Canal {i}</div>' for i in range(80))
 t=page('<nav><button id="live">Ao vivo</button></nav><section id="channels" class="overflow-y-auto">'+rows+'</section>','/live')
 t.locator('#r42').focus();t.evaluate('channels.innerHTML=channels.innerHTML');t.wait_for_timeout(120);t.keyboard.press('ArrowDown')
 rec('Ao vivo: atualização de lista com mesmo canal selecionado',focus(t),'r43');t.close()
 # Left and right boundary on carousel with an external adjacent action.
 t=page('<div style="display:flex"><div id="rail" style="width:345px;overflow-x:auto;display:flex"><button id="p1" style="min-width:170px">Cartão 1</button><button id="p2" style="min-width:170px">Cartão 2</button><button id="p3" style="min-width:170px">Último</button></div><button id="all">Ver todos</button></div>')
 t.locator('#p3').focus();t.evaluate('rail.scrollLeft=rail.scrollWidth');t.keyboard.press('ArrowRight')
 rec('Catálogo: direita no fim do carrossel deve alcançar Ver todos',focus(t),'all');t.close()
 # Marked content is focusable but virtualized (visible rows with placeholders, no exact role)
 t=page('<nav><button id="live">Ao vivo</button></nav><section class="overflow-y-auto"><div class="group" role="button" tabindex="0" id="r0">Canal A</div>'+('<div style="display:none">placeholder</div>'*40)+'<div class="group" role="button" tabindex="0" id="r1">Canal B</div></section>','/live')
 t.locator('#r0').focus();t.keyboard.press('ArrowDown')
 rec('Ao vivo: pular bloco grande de placeholders/itens ocultos',focus(t),'r1');t.close()
 # Generic Tab/combobox with keyboard event listener handles ArrowDown, but spatial handler consumes it.
 t=page('<div tabindex="0" role="combobox" aria-expanded="true" id="combo">Categoria</div><div role="listbox"><button id="opt1">Filmes</button><button id="opt2">Séries</button></div><script>window.handled=0;combo.addEventListener("keydown",e=>{if(e.key==="ArrowDown"){handled++;opt1.focus()}})</script>')
 t.locator('#combo').focus();t.keyboard.press('ArrowDown')
 rec('Busca/filtro: combobox personalizado recebe seta para baixo',{'handler':t.evaluate('handled'),'focus':focus(t)},{'handler':1,'focus':'opt1'});t.close()
 # Space/OK on aria-disabled div - native click should never fire, current active() validates and first() may not misclick.
 t=page('<div role="button" aria-disabled=true tabindex=0 id="disabled">Indisponível</div><button id="next">Próximo</button><script>window.clicked=0;disabled.onclick=()=>clicked++</script>')
 t.locator('#disabled').focus();t.keyboard.press('Enter')
 rec('OK em conteúdo indisponível não dispara clique',t.evaluate('clicked'),0);t.close()
 browser.close()
assert all(r['pass'] for r in reports), 'Regressão detectada'
