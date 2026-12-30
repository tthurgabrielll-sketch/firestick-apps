const {chromium}=require('playwright'),assert=require('node:assert/strict'),path=require('node:path');
(async()=>{const browser=await chromium.launch({headless:true,args:['--no-sandbox']});try{
 const page=await browser.newPage({viewport:{width:1280,height:720}});
 await page.setContent('<style>body{margin:0}.clicklayer{position:fixed;inset:0;opacity:0}</style><button id=player>Play</button><div id=dialog>Legitimate dialog</div><div class=ad-popup id=ad>Annoying popup</div><a class=clicklayer id=layer href="https://unknown.example/promotion"></a>');
 await page.addScriptTag({path:path.join(__dirname,'../internet/assets/page-shields.js')});
 assert.equal(await page.evaluate(()=>window.open('https://unknown.example/')===null),true);
 assert.equal(await page.locator('#ad').isVisible(),false);
 assert.equal(await page.locator('#layer').isVisible(),false);
 assert.equal(await page.locator('#dialog').isVisible(),true);
 assert.equal(await page.locator('#player').isVisible(),true);
 await page.evaluate(()=>{for(let i=0;i<500;i++){let d=document.createElement('div');d.id='ad'+i;d.className='ad-overlay';d.textContent='ad';document.body.appendChild(d)}});
 await page.waitForTimeout(350);
 assert.equal(await page.locator('#ad499').isVisible(),false);
 console.log('PASS: popup prevention, hidden advertising and intact ordinary media controls');
 }finally{await browser.close()}})().catch(e=>{console.error(e);process.exitCode=1});
