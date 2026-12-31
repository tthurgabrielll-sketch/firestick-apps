from pathlib import Path
from playwright.sync_api import sync_playwright
import json, os, time
root=Path(__file__).resolve().parent
nav=(root.parent.parent/'app/src/main/assets/tv-navigation.js').read_text()
results=[]
def check(name,value):
    results.append(bool(value));print(json.dumps({'test':name,'pass':bool(value)},ensure_ascii=False),flush=True);assert value,name
with sync_playwright() as p:
    b=p.chromium.launch(executable_path=os.environ.get('CHROMIUM_PATH','/usr/bin/chromium'),headless=True,args=['--no-sandbox','--disable-gpu','--disable-dev-shm-usage','--autoplay-policy=no-user-gesture-required'])
    c=b.new_context(viewport={'width':1280,'height':720});c.add_init_script(nav);data={}
    css='body{margin:0;background:#142236;color:white;font:18px sans-serif}button{padding:10px}video{display:block}.overflow-y-auto{overflow-y:auto;height:340px;width:380px}.group{height:68px;padding:10px;box-sizing:border-box;border:1px solid #555}'
    def route(r):
        u=r.request.url
        if '.webm' in u:r.fulfill(path=str(Path(os.environ['REGRESSION_MEDIA'])/('preview.webm' if 'preview' in u else 'movie.webm')),content_type='video/webm')
        elif u.startswith('https://fixture.invalid/'):r.fulfill(content_type='text/html',body='<html><head><meta charset="utf-8"><style>'+css+'</style></head><body>'+data['html']+'</body></html>')
        else:r.abort()
    c.route('**/*',route)
    def page(html,path='/series'):
        data['html']=html;t=c.new_page();t.on('pageerror',lambda e: print('JS ERROR',e));t.goto('https://fixture.invalid'+path);t.wait_for_timeout(150);return t
    def full(t,mid):t.wait_for_function(f'document.querySelector("[data-tv-screen]")?.querySelector("#{mid}") || document.querySelector("[data-tv-screen]")?.id==="{mid}"',timeout=6000)
    t=page('''<div data-episodes><button id="first">Assistir</button><button id="second">2. Segundo</button><button id="third" data-episode-number="3">Terceiro</button><button id="fourth">Próximo episódio</button></div><div id="host"></div><script>
    function ep(n){host.innerHTML=`<section data-player id="player${n}"><video id="video${n}" src="/movie.webm?v=${n}" width="640" height="360" autoplay></video><button id="next${n}">Próximo episódio</button></section>`;document.getElementById('next'+n).onclick=()=>ep(n+1)}
    first.onclick=()=>ep(1);second.onclick=()=>ep(2);third.onclick=()=>ep(3);fourth.onclick=()=>ep(4);</script>''')
    t.locator('#first').click();full(t,'video1');check('EP1 inicia tela cheia',True)
    # Automatic advance inside player, entire wrapper destroyed.
    t.evaluate('ep(2)');full(t,'video2');check('EP2 automático com player recriado',True)
    t.evaluate('ep(3)');full(t,'video3');check('EP3 automático com player recriado',True)
    t.evaluate('window.__webtvBack()');t.wait_for_timeout(150);t.evaluate('video3.pause();video3.play()');t.wait_for_timeout(400)
    check('Voltar mantém episódio atual fora de tela cheia',not t.evaluate('!!document.querySelector("[data-tv-screen]")'))
    t.locator('#second').click();full(t,'video2');check('Episódio com rótulo numérico abre automaticamente',True)
    t.evaluate('window.__webtvBack()');t.locator('#third').click();full(t,'video3');check('Episódio com atributo data-episode-number',True)
    t.evaluate('document.getElementById("next3").click()');full(t,'video4');check('Próximo episódio dentro da tela cheia',True)
    t.evaluate('window.__webtvBack()');t.locator('#fourth').click();full(t,'video4');check('Nova seleção do mesmo episódio restaura player',True);t.evaluate('window.__webtvBack()');t.evaluate('document.querySelector("[data-episodes]").insertAdjacentHTML("beforeend",`<button id="unknown">O quinto capítulo</button>`);unknown.onclick=()=>ep(5)');t.locator('#unknown').click();full(t,'video5');check('Seleção sem rótulo conhecido após Voltar',True)
    t.evaluate('window.__webtvBack()');t.evaluate('video5.dispatchEvent(new Event("ended"));ep(6)');full(t,'video6');check('Próximo episódio ao terminar anterior após Voltar',True);t.close()
    # Same wrapper, different element; must not stay on stale screenMedia.
    t=page('''<button id="watch">Assistir</button><div data-player id="wrap"><video id="v1" width="640" height="360" src="/movie.webm"></video></div><script>watch.onclick=()=>v1.play()</script>''')
    t.locator('#watch').click();full(t,'v1');t.evaluate('wrap.innerHTML=\'<video id="v2" width="640" height="360" src="/movie.webm?2" autoplay></video>\'');full(t,'v2');check('Troca do elemento de vídeo sem trocar wrapper',True)
    t.evaluate('window.__webtvBack()');t.evaluate('v2.src="/movie.webm?3";v2.play()');full(t,'v2');check('Novo episódio no mesmo elemento após Voltar',True);t.close()
    # Direct watch route, no matching label; primary playback triggers from playing.
    t=page('<video id="v" width="640" height="360" src="/movie.webm" autoplay></video>','/watch/2');full(t,'v');check('Rota de reprodução direta entra em tela cheia',True);t.close()
    t=page('<video id="v" width="640" height="360" src="/preview.webm" autoplay muted loop></video>','/watch/2');t.wait_for_timeout(600);check('Prévia de 3 segundos não recebe tela cheia',not t.evaluate('!!document.querySelector("[data-tv-screen]")'));t.close()
    # A real key hold sends one down and one up. Multiple nested row groups + frequent EPG updates.
    groups=''.join('<div class="batch">'+''.join(f'<div class="group" role="button" tabindex="0" id="r{i}"><span>Canal {i}</span><small>Programa</small></div>' for i in range(k,k+50))+'</div>' for k in range(0,3000,50))
    t=page('<header><button id="live">Ao vivo</button></header><main style="display:flex;padding-top:35px"><aside class="overflow-y-auto" style="width:220px"><button class="text-left" id="cat">Todos</button></aside><section id="guide" class="overflow-y-auto">'+groups+'</section></main><script>setInterval(()=>{for(let e of guide.querySelectorAll("small")){if(Math.random()<.003)e.textContent="Programa "+Date.now()}},100)</script>','/live')
    t.locator('#r48').focus();t.keyboard.press('ArrowDown');t.keyboard.press('ArrowDown');check('Navegação atravessa grupos de canais',t.evaluate('document.activeElement.id')=='r50')
    t.keyboard.down('ArrowDown');t.wait_for_timeout(3000);t.keyboard.up('ArrowDown');r=t.evaluate('Number(document.activeElement.id.slice(1))');check('Uma única pressão mantida percorre mais de 100 canais',r>=150)
    print(json.dumps({'focused':r,'scrollTop':t.evaluate('guide.scrollTop'),'hold_seconds':3},ensure_ascii=False),flush=True)
    t.wait_for_timeout(250);check('Soltar seta encerra rolagem imediatamente',t.evaluate('Number(document.activeElement.id.slice(1))')==r)
    t.keyboard.down('ArrowUp');t.wait_for_timeout(1500);t.keyboard.up('ArrowUp');check('Subida contínua funciona',t.evaluate('Number(document.activeElement.id.slice(1))')<r)
    t.evaluate('guide.scrollTop=0');before=t.evaluate('guide.scrollTop');scroll=t.evaluate('(()=>{let r=guide.getBoundingClientRect();return window.__webtvPointerScroll((r.left+20)/innerWidth,(r.bottom-15)/innerHeight,1,false,2)})()');check('Ponteiro rola a coluna antes da borda da TV',scroll and t.evaluate('guide.scrollTop')>before);t.close()
    b.close()
print('PASS',len(results),'new episode and guide checks',flush=True)
