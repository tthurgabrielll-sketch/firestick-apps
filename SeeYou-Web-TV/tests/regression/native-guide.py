"""Use the injected production adapter and an offline, stateful TV guide."""
from pathlib import Path
import os
from playwright.sync_api import sync_playwright

script=(Path(__file__).resolve().parents[2]/'app/src/main/assets/tv-navigation.js').read_text()
html="""<!doctype html><meta charset="UTF-8"><style>
body {margin:0} main {display:flex} aside{width:280px} section {width:900px}
.overflow-y-auto{overflow:auto;height:500px} .group{display:flex;height:68px}
button,input{min-height:40px}.w-64{width:230px}
</style>
<header><nav><button id="toplive">Ao vivo</button></nav><input type="search" placeholder="Buscar títulos"></header>
<main><aside><input type="search" placeholder="Buscar canal" id="lookup">
<div class="overflow-y-auto" id="cats"><button id="cat1" class="text-left" aria-pressed="true"><span>Filmes</span><span>55</span></button>
<button id="cat2" class="text-left"><span>Esportes</span><span>2</span></button></div></aside>
<section id="list" class="overflow-y-auto"></section></main>
<script>
const all=[Array.from({length:55},(_,i)=>'Cinema '+i),['Esporte HD','Esporte FHD']];
let group=0;
window.played=[];
function draw(){
 const q=lookup.value.toLowerCase();
 const items=q?all.flat().filter(n=>n.toLowerCase().includes(q)):all[group];
 list.innerHTML=items.map(n=>'<div role="button" class="group" tabindex="0"><div class="w-64"><p>'+n+'</p></div>'+
    '<div><div><p>Programa</p><p>10:00 - 11:00</p></div><div><p>Depois</p></div></div></div>').join('');
}
list.addEventListener('click',e=>played.push(e.target.closest('.group').firstElementChild.textContent));
lookup.addEventListener('input',draw);
[cat1,cat2].forEach((e,i)=>e.onclick=()=>{setTimeout(()=>{
 group=i;cat1.setAttribute('aria-pressed',String(!i));cat2.setAttribute('aria-pressed',String(!!i));draw();
},100)});
draw();
</script>"""
with sync_playwright() as pw:
    browser=pw.chromium.launch(executable_path=os.environ['CHROMIUM_PATH'],args=['--no-sandbox','--disable-dev-shm-usage'])
    page=browser.new_page(viewport={'width':1280,'height':720})
    errors=[]
    page.on('pageerror',lambda e:errors.append(str(e)))
    page.add_init_script('window.__seeyouFastTv=true;\n'+script)
    page.route('**/*',lambda r:r.fulfill(content_type='text/html',body=html))
    page.goto('https://fixture.invalid/live')
    def call(op,serial=0,i=0,q=''):
        return page.evaluate('a=>window.__tvGuide(...a)',[op,serial,i,q])
    def read():
        data=call('read')
        assert data and data['state']=='ready',data
        return data
    data=read()
    assert len(data['items'])==55 and data['groups']==['Filmes','Esportes']
    assert data['items'][0][0]=='Cinema 0' and '10:00' in data['items'][0][1]
    page.locator('#toplive').focus()
    page.keyboard.press('ArrowDown')
    assert page.evaluate('document.activeElement===lookup')
    page.keyboard.press('ArrowDown')
    assert page.evaluate('document.activeElement===list.firstElementChild')
    page.locator('#cat1').focus()
    page.keyboard.press('ArrowUp')
    assert page.evaluate('document.activeElement===lookup')
    serial=data['serial']
    assert call('search',serial,0,'Esporte')['state']=='changed'
    data=read()
    assert data['term']=='Esporte' and [e[0] for e in data['items']]==['Esporte HD','Esporte FHD']
    assert call('prepare',serial,1)['state']=='stale'
    assert call('prepare',data['serial'],1)['state']=='prepared'
    page.keyboard.press('Enter')
    assert page.evaluate('played')==['Esporte FHD']
    data=read()
    assert call('search',data['serial'],0,'sem resultado')['state']=='changed'
    data=read()
    assert data['items']==[]
    assert call('search',data['serial'],0,'')['state']=='changed'
    data=read()
    assert len(data['items'])==55
    assert call('category',data['serial'],1)['state']=='changed'
    page.wait_for_function('cat2.getAttribute("aria-pressed")==="true"')
    data=read()
    assert data['active']==1 and len(data['items'])==2
    page.evaluate('list.children[1].firstElementChild.textContent="Outro"')
    assert call('prepare',data['serial'],1)['state']=='stale'
    data=read()
    assert call('prepare',data['serial'],0)['state']=='prepared'
    page.evaluate('list.firstElementChild.firstElementChild.textContent="Substituto"')
    page.keyboard.press('Enter')
    assert page.evaluate('played')==['Esporte FHD']
    page.evaluate('draw()')
    data=read()
    assert call('category',data['serial'],0)['state']=='changed'
    page.wait_for_function('list.children.length===55')
    data=read()
    assert call('prepare',data['serial'],45)['state']=='prepared'
    page.keyboard.press('Enter')
    assert page.evaluate('played')==['Esporte FHD','Cinema 45']
    assert call('menu') and page.evaluate('document.activeElement===toplive')
    page.evaluate("history.pushState({},'', '/catalog');document.body.append(document.createElement('b'))")
    page.wait_for_function("!document.documentElement.hasAttribute('data-tv-live')")
    assert call('read') is None
    assert not errors,errors
    print('PASS live search, keyboard path, cross-category results, clear, delayed category, stale rows, offscreen OK and menu')
    browser.close()
