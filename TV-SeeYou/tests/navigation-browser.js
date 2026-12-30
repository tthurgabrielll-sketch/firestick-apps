const {chromium}=require('playwright'), assert=require('node:assert/strict'),path=require('node:path');
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROME_BIN||'/usr/bin/chromium',headless:true,args:['--no-sandbox']});
 try{
 const page=await browser.newPage({viewport:{width:1280,height:720}});
 await page.setContent(`<style>body{margin:0;background:#101722;color:white;font:20px sans-serif}header a{color:#81b4ff;text-decoration:none;font-size:29px;font-weight:700}header{height:74px;display:flex;justify-content:space-between;align-items:center;padding:0 25px}.categories{height:50px;display:flex;gap:14px;padding:0 18px}button{font:inherit;background:#152d48;color:white;border:1px solid #789;border-radius:6px}main{padding:12px 20px}section{margin-bottom:25px;display:flex;gap:12px;overflow-x:auto}section button{flex:none;width:220px;height:125px}.floating{position:fixed;bottom:14px;left:25%;width:50%;height:58px;display:flex;background:#182c44;border-radius:30px;z-index:10}.floating button{flex:1}#overlay{position:fixed;inset:0;background:#000a;display:grid;place-items:center;z-index:20}#overlay>div{background:#456;padding:70px}</style><header><a href="#">SeeYou</a><button id=search>Buscar</button></header><div class=categories>${['Início','Filmes','Séries','Doramas','ShortDrama','Animes','YouTube'].map(x=>'<button>'+x+'</button>').join('')}</div><main>${Array.from({length:7},(_,r)=>'<section>'+Array.from({length:10},(_,i)=>'<button id="r'+r+'c'+i+'">Card '+r+' '+i+'</button>').join('')+'</section>').join('')}</main><div class=floating><button id=home>Início</button><button id=explore>Explorar</button><button id=live>Ao Vivo</button><button id=profile>Perfil</button></div><script>window.homeClicks=0;home.onclick=()=>homeClicks++;live.onclick=()=>{const d=document.createElement('div');d.id='overlay';d.innerHTML='<div><p>Canais em manutenção</p><button id=understood>Entendi</button></div>';document.body.appendChild(d);understood.onclick=()=>{d.remove();home.focus()};};</script>`);
 const source=process.env.NAV_SCRIPT||path.join(__dirname,'../tv/assets/navigation.js');
 await page.addScriptTag({path:source});
 await page.waitForSelector('[data-firetv-menu]');
 const by=()=>page.locator('[data-firetv-focus=true]').getAttribute('id'),move=dir=>page.evaluate(d=>window.__tvRemote.move(d),dir);
 const bar=page.locator('[data-firetv-menu]');
 assert.equal(await bar.count(),1);assert.equal(await bar.locator('button').count(),4);
 const bounds=await bar.boundingBox();assert(bounds.y<10);assert(bounds.x>230);assert(bounds.x+bounds.width<1100);
 assert(await page.locator('#search').isVisible());
 assert.equal(await page.locator('.categories button').count(),7);
 await page.locator('#r0c0').focus();await move('right');assert.equal(await by(),'r0c1');
 if(process.env.SEEYOU_SCREENSHOT)await page.screenshot({path:process.env.SEEYOU_SCREENSHOT});
 for(let i=0;i<8;i++)await move('right');assert.equal(await by(),'r0c9');await move('right');assert.equal(await by(),'r0c9');
 await page.locator('#r0c0').focus();await move('down');assert.equal(await by(),'r1c0');
 for(let i=0;i<5;i++)await move('down');assert.equal(await by(),'r6c0');
 await move('down');assert.equal(await by(),'r6c0');
 await page.evaluate(()=>window.__tvRemote.focusMenu());assert.match(await by(),/home|explore|live|profile/);
 await move('down');assert.equal(await by(),'r6c0');
 await page.evaluate(()=>window.__tvRemote.focusMenu());for(let i=0;i<5&&await by()!=='live';i++){const v=await by();await move(v==='profile'?'left':'right');}assert.equal(await by(),'live');
 await page.evaluate(()=>window.__tvRemote.target());await page.waitForSelector('#overlay');await move('down');assert.equal(await by(),'understood');
 await page.evaluate(()=>window.__tvRemote.target());await page.waitForSelector('#overlay',{state:'detached'});
 await page.evaluate(()=>window.__tvRemote.target());assert.equal(await page.evaluate(()=>homeClicks),0);
 console.log('PASS: real Chromium, original floating menu at top, all 4 tabs, categories, directional shelves, bottom boundary, menu return and modal single-click');
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
