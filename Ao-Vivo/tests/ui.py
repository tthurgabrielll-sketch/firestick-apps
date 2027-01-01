"""Regressão offline de HTML e JS no Chromium desktop. Não exercita o código Android."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import os
assets=Path(__file__).resolve().parents[1]/'app/src/main/assets'
script=(assets/'protecao.js').read_text()
with sync_playwright() as p:
    browser=p.chromium.launch(headless=True,executable_path=os.getenv('CHROMIUM','/usr/bin/chromium'),args=['--disable-dev-shm-usage'])
    page=browser.new_page(reduced_motion="reduce")
    errors=[]
    page.on("pageerror",lambda e:errors.append(str(e)))
    for width,height in [(960,540),(1280,720),(1920,1080),(3840,2160)]:
        page.set_viewport_size({"width":width,"height":height})
        page.goto((assets/'home.html').as_uri())
        assert page.locator('#g a').count()==8
        assert page.locator('#g a span').all_inner_texts()==['Pesquisar','Google','YouTube','Twitch','PobreFlix','Multicanais HD','Multicanais IM','FuteMAX']
        assert page.locator('#add').is_visible()
        page.evaluate('st(156,23);mv(4);mv(1)')
        assert 'Multicanais HD' in page.evaluate('document.activeElement.textContent')
        assert page.evaluate('document.querySelector("footer").getBoundingClientRect().bottom<innerHeight')
        if width==1280 and os.getenv('PREVIEW'): page.screenshot(path=os.getenv('PREVIEW'))
        page.evaluate("""render(Array.from({length:100},(_,i)=>['Site '+(i+1)+' <img onerror=x> teste',0]),0);
            for(let i=0;i<25;i++)mv(4)""")
        assert page.evaluate("f===100 && document.activeElement===grid.lastChild && grid.scrollTop>0")
        assert page.locator('#g img').count()==0
        assert page.evaluate("document.activeElement.getBoundingClientRect().bottom<add.getBoundingClientRect().top")
        assert page.evaluate("mv(4);document.activeElement===add")
        assert page.evaluate("mv(-4);document.activeElement===grid.lastChild")
        assert page.evaluate("render([],0);mv(1);document.activeElement===add")
        page.evaluate("privateHome();t()")
        assert not page.locator('#add').is_visible()
        assert page.locator('#d').inner_text()=='Sessão privada'
        print('Grade, foco e rolagem OK',width,height)
    page.set_viewport_size({'width':1280,'height':720})
    def serve(route):
        route.fulfill(content_type='text/html',body="""<!doctype html><body>
            <div class='ad-banner'>Anúncio</div><div id='over' style='position:fixed;inset:0;opacity:0;z-index:9999'></div>
            <div id='player' style='position:fixed;inset:0;opacity:0;z-index:9999'><video controls></video></div>
            <button>Continuar</button><iframe src='about:blank'></iframe><form><input></form></body>""")
    page.route('**/*',serve)
    for domain in ['example.org','www.youtube.com','accounts.google.com','checkout.stripe.com']:
        page.goto('https://'+domain+'/')
        page.evaluate('window.original=JSON.parse;window.responseJSON=Response.prototype.json;void 0')
        page.evaluate(script);page.evaluate(script)
        assert page.evaluate('JSON.parse===window.original && Response.prototype.json===window.responseJSON')
        if domain in ['accounts.google.com','checkout.stripe.com']:
            assert page.evaluate("!window.__aoVivo")
            continue
        assert not page.locator('.ad-banner').is_visible()
        assert page.locator('video,iframe,button,input').count()==4
        assert page.evaluate("getComputedStyle(document.querySelector('#player')).pointerEvents!=='none'")
        if domain=='example.org':
            assert page.evaluate("getComputedStyle(document.querySelector('#over')).pointerEvents==='none'")
            page.evaluate("""document.body.innerHTML='<p>Clique em Permitir para confirmar que você não é um robô.</p>'""")
            page.wait_for_function("window.__aoVivo.scam===true",timeout=3000)
    assert not errors,errors
    print("Simulação de anúncio, player, fraude, login e pagamento OK")
    browser.close()
