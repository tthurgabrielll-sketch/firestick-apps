// Optional real-browser fixture. Requires Playwright and Chromium available locally.
const { chromium } = require('playwright');
const assert=require('node:assert/strict'),path=require('node:path');
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH||'/usr/bin/chromium',args:['--no-sandbox']});
 try{
   const page=await browser.newPage();let networkAds=0,playerHits=0;
   await page.addInitScript({path:path.join(__dirname,'../app/src/main/assets/protection.js')});
   await page.route('**/*',route=>{
     const u=new URL(route.request().url());
     if(u.hostname==='doubleclick.net'){networkAds++;return route.fulfill({status:200,body:'ad'});}
     if(u.pathname.includes('/youtubei/v1/player')){playerHits++;return route.fulfill({contentType:'application/json',body:JSON.stringify({adPlacements:[{}],playerAds:[{}],videoDetails:{id:'test'},streamingData:{formats:[{url:'https://r1.googlevideo.com/videoplayback?x=1'}]}})});}
     return route.fulfill({contentType:'text/html',body:'<!doctype html><html><head><script>window.ytInitialPlayerResponse={adSlots:[1],videoDetails:{title:"Test"}};</script></head><body><div id="ad" class="adsbygoogle">Publicidade</div><div id="content">Conteúdo</div></body></html>'});
   });
   await page.goto('https://www.youtube.com/fixture');
   assert.equal(await page.evaluate(()=>window.open('https://doubleclick.net/')),null);
   assert.equal(await page.locator('#ad').evaluate(x=>getComputedStyle(x).display),'none');
   assert.ok(await page.locator('#content').isVisible());
   assert.equal(await page.evaluate(()=>ytInitialPlayerResponse.adSlots),undefined);
   assert.equal(await page.evaluate(async()=> (await fetch('https://doubleclick.net/ad')).status),204);
   const actual=await page.evaluate(async()=> (await fetch('/youtubei/v1/player')).json());
   assert.equal(actual.playerAds,undefined);assert.equal(actual.adPlacements,undefined);
   assert.equal(actual.videoDetails.id,'test');assert.equal(actual.streamingData.formats.length,1);
   assert.equal(networkAds,0);assert.equal(playerHits,1);
   console.log('11 Chromium fixture checks passed');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exit(1);});
