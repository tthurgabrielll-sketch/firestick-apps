/* Local synthetic fixture: fixed bottom bar, unlabeled update overlay, horizontal shelves.
 * No live site or stream is accessed. Run with playwright installed and CHROME_BIN set. */
const {chromium}=require('playwright'),assert=require('node:assert/strict'),path=require('node:path');
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROME_BIN||'/usr/bin/chromium',args:['--no-sandbox'],headless:true});
 try{
 const page=await browser.newPage({viewport:{width:1000,height:600}});
 await page.setContent(`<style>*{box-sizing:border-box}body{margin:0;font:18px sans-serif}header{height:64px;position:fixed;top:0;left:0;right:0;background:#111;z-index:4;display:flex}main{padding:80px 20px 95px}section{margin:10px 0 30px;display:flex;gap:12px;overflow-x:auto}section button{flex:none;width:228px;height:125px}nav{position:fixed;bottom:0;left:0;right:0;height:70px;background:#111;z-index:4;display:flex}button{cursor:pointer}nav button,header button{flex:1}#overlay{position:fixed;inset:0;background:#0009;z-index:6;display:flex;align-items:center;justify-content:center}#overlay div{background:white;padding:55px}</style><header><button id="top" title="Buscar">Busca</button></header><main>${Array.from({length:5},(_,r)=>'<section>'+Array.from({length:10},(_,i)=>'<button id="r'+r+'c'+i+'">Card '+r+' '+i+'</button>').join('')+'</section>').join('')}</main><nav><button id="home">Início</button><button id="live">Ao vivo</button></nav><script>window.homeClicks=0;home.onclick=()=>homeClicks++;live.onclick=()=>{const d=document.createElement('div');d.id='overlay';d.innerHTML='<div><p>Atualização</p><button id="understood">Entendi</button></div>';document.body.appendChild(d);understood.onclick=()=>{d.remove();home.focus()};};</script>`);
 await page.addScriptTag({path:path.join(__dirname,'../tv/assets/navigation.js')});
 const move=dir=>page.evaluate(d=>window.__tvRemote.move(d),dir);
 const focused=()=>page.locator('[data-firetv-focus=true]').getAttribute('id');
 await page.locator('#r0c0').focus();await move('right');assert.equal(await focused(),'r0c1');
 for(let i=0;i<8;i++)await move('right');assert.equal(await focused(),'r0c9');await move('right');assert.equal(await focused(),'r0c9');
 await page.locator('#r0c0').focus();await move('down');assert.equal(await focused(),'r1c0');
 await page.locator('#r4c0').focus();await page.evaluate(()=>window.scrollTo(0,document.body.scrollHeight));await move('down');assert.equal(await focused(),'home');await move('down');assert.equal(await focused(),'home');await move('right');assert.equal(await focused(),'live');
 await page.evaluate(()=>window.__tvRemote.target());await page.waitForSelector('#overlay');await move('down');assert.equal(await focused(),'understood');await page.evaluate(()=>window.__tvRemote.target());await page.waitForSelector('#overlay',{state:'detached'});await page.evaluate(()=>window.__tvRemote.target());assert.equal(await page.evaluate(()=>homeClicks),0);
 await page.waitForTimeout(400);await move('up');assert.notEqual(await focused(),'home');assert.equal(await page.evaluate(()=>homeClicks),0);
 console.log('Browser navigation: shelves, bottom boundary, modal focus and no accidental Home passed');
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
