from pathlib import Path
from playwright.sync_api import sync_playwright
import os
nav=(Path(__file__).resolve().parents[2]/'app/src/main/assets/tv-navigation.js').read_text()
rows=''.join(f'<button role="button" data-channel-id="{i}" style="display:block;width:100%;height:44px" id="row{i}">Canal {i}</button>' for i in range(200))
body='''<meta name="viewport" content="width=device-width, initial-scale=1"><nav><button id="home">Início</button><button id="live">Ao vivo</button><button id="settings">Configurações</button></nav><main></main><script>live.onclick=()=>{history.pushState({},'', '/ao-vivo');document.querySelector('main').innerHTML='<div id="guide" class="overflow-y-auto" style="height:160px;overflow:auto">'''+rows+'''</div>'}</script>'''
with sync_playwright() as p:
    browser=p.chromium.launch(executable_path=os.environ.get('CHROMIUM_PATH','/usr/bin/chromium'),headless=True,args=['--no-sandbox','--disable-gpu','--disable-dev-shm-usage'])
    ctx=browser.new_context(viewport={'width':844,'height':390},is_mobile=True,has_touch=True,user_agent='Mozilla/5.0 (Linux; Android 14; Moto G24) AppleWebKit/537.36 Chrome/125.0 Mobile Safari/537.36')
    page=ctx.new_page()
    errors=[]
    page.on('pageerror',lambda err: errors.append(str(err)))
    ctx.route('**/*',lambda route:route.fulfill(content_type='text/html; charset=utf-8',body='<!doctype html>'+body))
    page.goto('https://fixture.invalid/')
    page.evaluate('window.__seeyouLiveOnly=true;window.__seeyouTouchDevice=true;'+nav)
    page.wait_for_url('**/ao-vivo')
    page.wait_for_selector('html[data-tv-live-only]')
    assert page.locator('meta[name=viewport]').get_attribute('content')=='width=device-width, initial-scale=1'
    page.locator('#home').wait_for(state='hidden',timeout=5000)
    assert not page.locator('#home').is_visible()
    assert page.locator('#settings').is_visible()
    assert page.evaluate('document.activeElement===document.body')
    page.locator('#guide').evaluate('(e)=>e.scrollTop=400')
    page.wait_for_timeout(600)
    assert page.locator('#guide').evaluate('(e)=>e.scrollTop')==400
    page.locator('#row10').tap()
    assert page.locator('#guide').evaluate('(e)=>e.scrollTop')>0
    assert not page.locator('.webtv-focused').count()
    assert not errors,errors
    browser.close()
print('PASS: touch live route, viewport, menu, no auto-focus, native scroll, no JS exceptions',flush=True)
