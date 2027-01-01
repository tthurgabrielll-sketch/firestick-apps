"""Offline, original 1,500-row guide fixture: real keyboard + slow CPU."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import os
nav=(Path(__file__).resolve().parents[2]/'app/src/main/assets/tv-navigation.js').read_text()
rows=''.join(f'<div role="button" class="group" tabindex="0" id="r{i}"><span>Canal {i}</span><small>Programa de teste</small></div>' for i in range(1500))
html=f'''<!doctype html><style>
body{{margin:0}}header{{height:90px}}main{{display:flex}}
.overflow-y-auto{{overflow-y:auto;height:500px}}
aside{{width:240px}}#guide{{width:1000px}}.group{{height:65px;box-sizing:border-box;border:1px solid #777}}
</style><header><nav><button id="live">Ao vivo</button></nav><div id="panel"></div></header><main>
<aside class="overflow-y-auto"><button id="cat" class="text-left">Todos</button><button class="text-left">Esportes</button></aside>
<section class="overflow-y-auto" id="guide">{rows}</section></main><script>
window.guideUpdates=0;
guide.addEventListener('focusin',e=>{{guideUpdates++;panel.textContent='Programa '+e.target.id;const end=performance.now()+12;while(performance.now()<end){{}}}});
</script>'''
with sync_playwright() as p:
    browser=p.chromium.launch(executable_path=os.environ.get('CHROMIUM_PATH','/usr/bin/chromium'),args=['--no-sandbox','--disable-dev-shm-usage'])
    for fast in (True,False):
        context=browser.new_context(viewport={'width':1280,'height':720})
        context.add_init_script(('window.__seeyouFastTv=true;\n' if fast else '')+nav)
        context.route('**/*',lambda r:r.fulfill(content_type='text/html',body=html) if r.request.url.startswith('https://fixture.invalid') else r.abort())
        page=context.new_page()
        errors=[]
        page.on('pageerror',lambda e:errors.append(str(e)))
        page.goto('https://fixture.invalid/live')
        page.locator('#r10').focus()
        page.keyboard.press('ArrowDown')
        assert page.evaluate('document.activeElement.id')=='r11','tap moves exactly one row'
        page.keyboard.press('ArrowUp')
        assert page.evaluate('document.activeElement.id')=='r10','tap up moves exactly one row'
        if fast:
            cdp=context.new_cdp_session(page)
            cdp.send('Emulation.setCPUThrottlingRate',{'rate':4})
            page.evaluate('window.guideUpdates=0')
            page.keyboard.down('ArrowDown')
            page.wait_for_timeout(2100)
            cursor=page.evaluate('document.querySelector(".webtv-guide-cursor")?.id')
            assert cursor and int(cursor[1:])>=30,(cursor,'hold travels rows')
            assert page.evaluate('guideUpdates')<=2,'no focus storm during hold'
            page.keyboard.up('ArrowDown')
            committed=page.evaluate('document.activeElement.id')
            assert committed.startswith('r') and int(committed[1:])>=int(cursor[1:]),'release commits highlighted channel'
            cursor=committed
            assert page.evaluate('guideUpdates')<=3,'at most initial and final channel focus'
            assert not page.evaluate('!!document.querySelector(".webtv-guide-cursor")')
            scroll=page.evaluate('guide.scrollTop')
            page.wait_for_timeout(300)
            assert page.evaluate('guide.scrollTop')==scroll,'no queued movements after release'
            assert page.evaluate('(()=>{const r=document.activeElement.getBoundingClientRect(),b=guide.getBoundingClientRect();return r.top>=b.top-1&&r.bottom<=b.bottom+1})()'),'selection visible'
            page.keyboard.press('ArrowLeft')
            assert page.evaluate('document.activeElement.id')=='cat'
            page.keyboard.press('ArrowRight')
            assert page.evaluate('document.activeElement.id')==cursor
            print('PASS TV hold: channel',cursor,'updates',page.evaluate('guideUpdates'))
        else:
            assert not page.evaluate('!!document.querySelector("[data-tv-fast-guide]")'),'mobile path unchanged'
        assert not errors,errors
        context.close()
    browser.close()
print('PASS Fire TV and standard navigation')
