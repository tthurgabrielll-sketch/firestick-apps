"""Offline TV remote test with a focus-driven details panel and nested EPG."""
from pathlib import Path
import os
from playwright.sync_api import sync_playwright

nav = Path(os.getenv('NAV', 'app/src/main/assets/tv-navigation.js')).read_text()
html = """<!doctype html><style>
#guide{overflow:auto;height:490px} .group{height:65px;white-space:nowrap}
</style><header><button>Ao vivo</button><div id="panel"></div></header>
<section id="guide" class="overflow-auto"></section>
<script>
guide.innerHTML=Array.from({length:200},(_,i)=>
  '<div><div role="button" tabindex="0" class="group" id="r'+i+'">Canal '+i+
  '<button>Programa</button>'.repeat(20)+'</div></div>').join('');
window.updates=0;window.clicks=[];
guide.addEventListener('focusin',()=>{window.updates++;panel.innerHTML='<span>Detalhes</span>'.repeat(40)});
guide.onclick=e=>clicks.push(e.target.id);
setInterval(()=>panel.textContent='Agora',1000);
</script>"""
with sync_playwright() as pw:
    browser = pw.chromium.launch(executable_path=os.getenv('CHROMIUM_PATH','/usr/bin/chromium'),args=['--no-sandbox'])
    page = browser.new_page()
    page.add_init_script('window.__seeyouFastTv=true;\n'+nav)
    page.route('**/*', lambda r:r.fulfill(content_type='text/html',body=html))
    page.goto('https://fixture.invalid/live')
    page.locator('#r1').focus()
    assert page.evaluate('window.updates > 0'), 'focusin counter did not register initial focus'
    page.evaluate('updates=0')
    for i in range(10):
        page.keyboard.press('ArrowDown',delay=18)
    page.wait_for_timeout(250)
    state = page.evaluate('[document.activeElement.id,updates]')
    print('10 taps:',state)
    assert state[0]=='r11' and 1 <= state[1] <= 2
    page.keyboard.press('ArrowDown')
    page.keyboard.press('ArrowDown')
    page.keyboard.press('Enter')
    page.wait_for_timeout(250)
    assert page.evaluate('clicks') == ['r13']
    assert page.evaluate('document.activeElement.id')=='r13'
    # Shape observed on /live: direct siblings with a name cell and no IDs.
    for count in (55,1500,2500):
        page.evaluate("""n=>{
            guide.className='overflow-y-auto';
            guide.style.height='490px';
            guide.scrollTop=0;
            guide.innerHTML=Array.from({length:n},(_,i)=>
              '<div class="group" role="button" tabindex="0" style="display:flex;height:68px">'+
              '<div class="w-64"><img loading="lazy" width="36" height="24" alt="" src="data:image/svg+xml,%3Csvg xmlns=%22http://www.w3.org/2000/svg%22/%3E">Canal '+i+'</div>'+
              '<div>'+'<span>Programa</span>'.repeat(12)+'</div></div>').join('');
            guide.onclick=e=>clicks.push(e.target.firstElementChild.textContent);
            guide.children[1].focus();
            updates=0;clicks=[];
        }""",count)
        page.wait_for_timeout(150)
        page.evaluate("""()=>{
          const q=guide.querySelectorAll.bind(guide);
          window.scans=0;
          guide.querySelectorAll=(s)=>{if(s==='[role=button].group')scans++;return q(s)};
          window.timerEPG=setInterval(()=>guide.children[2].lastElementChild.firstElementChild.textContent=String(Date.now()),100);
        }""")
        for i in range(10):
            page.keyboard.press('ArrowDown',delay=18)
        page.wait_for_timeout(250)
        result=page.evaluate('[document.activeElement===guide.children[11],updates,scans]')
        print(count,'channels',result,flush=True)
        assert result[0] and 1<=result[1]<=2 and result[2]==0,result
        page.keyboard.down('ArrowDown')
        page.wait_for_timeout(1000)
        page.keyboard.up('ArrowDown')
        selected=page.evaluate('document.activeElement.firstElementChild.textContent')
        page.keyboard.press('Enter')
        assert page.evaluate('clicks')==[selected]
        page.evaluate('clearInterval(timerEPG);delete guide.querySelectorAll')
    browser.close()
