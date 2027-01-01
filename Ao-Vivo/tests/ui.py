"""Offline browser smoke tests for the recovered assets; no external sites opened."""
from pathlib import Path
import os
from playwright.sync_api import sync_playwright

ASSETS=Path(__file__).resolve().parents[1]/'app/src/main/assets'
HOME=(ASSETS/'home.html').read_text()
PROTECT=(ASSETS/'protecao.js').read_text()
with sync_playwright() as p:
    browser=p.chromium.launch(executable_path=os.environ.get('CHROMIUM'),args=['--no-sandbox'])
    page=browser.new_page(viewport={'width':1920,'height':1080})
    errors=[]
    page.on('pageerror',lambda e: errors.append(str(e)))
    page.route('**/*',lambda r:r.abort())
    page.set_content(HOME)
    assert page.locator('#g a').count()==10
    if os.environ.get('PREVIEW'):page.screenshot(path=os.environ['PREVIEW'])
    names=page.locator('#g .name').all_inner_texts()
    assert names==['Multicanais HD','Multicanais IM','FuteMAX','Fute Plus','BRFlix LAT','BRFlix Online','SeeYou','PobreFlix','Stream Verde','Adicionar atalho'], names
    assert page.evaluate("document.activeElement.querySelector('.name').textContent")=='Multicanais HD'
    assert page.locator('#search').get_attribute('href')=='app://buscar'
    assert page.locator('#search').bounding_box()['y'] < page.locator('#g').bounding_box()['y']
    page.evaluate('mv(1);mv(-4)');assert page.evaluate('document.activeElement.id')=='search'
    page.evaluate("window.clickedSearch=false;document.getElementById('search').addEventListener('click',e=>{e.preventDefault();window.clickedSearch=true});ok()")
    assert page.evaluate('window.clickedSearch')
    page.evaluate('mv(4)');assert page.evaluate("document.activeElement.querySelector('.name').textContent")=='Multicanais IM'
    page.evaluate('st(42)'); assert '42 bloqueios' in page.locator('#q').inner_text()
    assert page.locator('#g a[href="https://seeyou.tube/"]').count()==1
    assert page.locator('#g a[href*="twitch"]').count()==0
    page.evaluate('focusAt(0); mv(4); mv(4); mv(1); mv(1)')
    assert page.evaluate("document.activeElement.querySelector('.name').textContent")=='Adicionar atalho'
    assert page.evaluate('document.querySelector("#g").scrollHeight <= document.querySelector("#g").clientHeight+2')
    page.evaluate("setShortcuts(Array.from({length:20},(_,i)=>({name:'Teste '+i,url:'https://example.test/'+i,original:0,icon:''})),false); focusAt(0); mv(4); mv(4); mv(4); mv(4)")
    assert page.evaluate("document.activeElement.querySelector('.name').textContent")=='Teste 16'
    assert page.evaluate("document.querySelector('#g').scrollTop > 0")
    page.evaluate("""setShortcuts([{name:'<img onerror=alert(1)>',url:'https://example.test/',original:0,icon:''}],false)""")
    assert page.locator('#g img').count()==0
    assert page.locator('#g .name').nth(0).inner_text()=='<img onerror=alert(1)>'
    for w,h in [(1920,1080),(1280,720),(393,873)]:
        page.set_viewport_size({'width':w,'height':h})
        page.goto("about:blank")
        page.set_content(HOME)
        assert page.evaluate('document.documentElement.scrollWidth <= innerWidth')
        assert page.evaluate('document.documentElement.scrollHeight <= innerHeight')
        assert page.locator('#search').is_visible()
        assert page.locator('footer').bounding_box()['y']+page.locator('footer').bounding_box()['height']<=h
    assert not errors, errors
    print('PASS: new order, SeeYou, no Twitch, Google bar D-pad activation, custom shortcuts, all TV tiles visible, 1080p/720p/mobile fit')
    page.unroute('**/*')
    page.route('https://fixture.test/**',lambda r:r.fulfill(status=200,content_type='text/html',body='<html><body><p id="content">Conteúdo local</p><div class="ad-banner" id="ad">Publicidade fictícia</div></body></html>'))
    page.route('**/*',lambda r:r.abort())
    page.unroute('https://fixture.test/**')
    page.route('https://fixture.test/**',lambda r:r.fulfill(status=200,content_type='text/html',body='<html><body><p id="content">Conteúdo local</p><div class="ad-banner" id="ad">Publicidade fictícia</div></body></html>'))
    page.goto('https://fixture.test/')
    page.evaluate(PROTECT)
    page.wait_for_function("getComputedStyle(document.querySelector('#ad')).display==='none'",timeout=4000)
    assert page.locator('#content').is_visible()
    page.evaluate(PROTECT)
    assert page.locator('#__c').count()==1
    print('PASS: fake ad hidden, page content preserved, duplicate injection guarded')
    browser.close()
