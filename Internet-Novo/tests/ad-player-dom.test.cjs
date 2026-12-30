/* Real Chromium DOM fixture: no external sites, streams, real QR codes or credentials. */
const fs=require('node:fs'), path=require('node:path'),os=require('node:os'),cp=require('node:child_process'),assert=require('node:assert/strict');
const root=fs.mkdtempSync(path.join(os.tmpdir(),'internet-dom-'));
const file=path.join(root,'fixture.html'),profile=path.join(root,'chrome');
const assets=path.join(__dirname,'../app/src/main/assets');
const cosmetic=fs.readFileSync(path.join(assets,'cosmetic.js'),'utf8').replace(/<\/script/gi,'<\\/script');
const fullscreen=fs.readFileSync(path.join(assets,'player-fullscreen.js'),'utf8').replace(/<\/script/gi,'<\\/script');
fs.writeFileSync(file,`<!doctype html><meta charset="utf-8"><style>
body{margin:10px;background:#101010;color:white}#video{position:absolute;left:20px;top:260px;width:330px;height:180px;background:black}
#frame{position:absolute;left:420px;top:260px;width:330px;height:180px;}#qr,#legit{width:220px}
</style><body>
<div id="promo" class="mc-bonus-banner">GANHE R$ 20 EM BÔNUS Entre no Telegram</div>
<a id="affiliate" href="https://unreal-example.bet.br/">Aposte</a>
<a id="telegram" href="https://t.me/example">Contato</a>
<div class="popup" id="legit"><div class="g-recaptcha">Real challenge placeholder</div>Confirm you're not a robot</div>
<div id="qr" class="qr-overlay">Confirm you're not a robot <span>18+</span><canvas aria-label="QR code"></canvas></div>
<div class="ad-overlay" id="adqr">Confirm you're not a robot <span>18+</span><canvas aria-label="QR code"></canvas></div>
<video id="video" preload="none"></video>
<iframe id="frame" title="Test player" srcdoc="<p>Placeholder</p>" allowfullscreen></iframe>
<div id="brand" class="popup">Chillbet</div>
<div id="brandqr" class="qr-overlay">Confirm you're not a robot <span>18+</span><canvas aria-label="QR code"></canvas><span>Chillbet</span></div>
<div id="editorial">Chillbet no noticiário</div>
<div id="results">PENDING</div>
<script>${cosmetic}</script>
<script>
const fullscreen=${fullscreen};
const v=document.getElementById('video'), f=document.getElementById('frame');
let videoCalled=0,frameCalled=0;
v.requestFullscreen=function(){videoCalled++;return Promise.resolve()};
f.requestFullscreen=function(){frameCalled++;return Promise.resolve()};
setTimeout(function(){
 let late=document.createElement('a');late.id='late';late.href='https://t.me/test';late.textContent='GANHE R$ 20 EM BÔNUS Entre no Telegram';
 document.body.appendChild(late);
},150);
setTimeout(function(){
 let r=v.getBoundingClientRect(),fr=f.getBoundingClientRect();
 let result=fullscreen((r.left+r.width/2)/innerWidth,(r.top+r.height/2)/innerHeight);
 let frameResult=fullscreen((fr.left+fr.width/2)/innerWidth,(fr.top+fr.height/2)/innerHeight);
 let hidden=id=>getComputedStyle(document.getElementById(id)).display==='none';
 let checks=[
 ['known banner',hidden('promo')],['gambling link',hidden('affiliate')],['ordinary Telegram preserved',!hidden('telegram')],
 ['real challenge preserved',!hidden('legit')],['ambiguous QR preserved with warning',!hidden('qr')&&!!document.getElementById('__internetQrWarning')],
 ['ad-context QR hidden',hidden('adqr')],['dynamic promo hidden',hidden('late')],
 ['brand overlay hidden',hidden('brand')],['brand QR hidden',hidden('brandqr')],['editorial retained',!hidden('editorial')],
 ['video fullscreen',result==='fullscreen-requested'&&videoCalled===1],
 ['allowed frame fullscreen',frameResult==='fullscreen-requested'&&frameCalled===1]];
 document.getElementById('results').textContent='FIXTURE_'+checks.filter(c=>c[1]).length+'_OF_'+checks.length+' '+JSON.stringify(checks);
},1700);
</script></body>`);
try{
 const bin=process.env.CHROMIUM_PATH||'/usr/bin/google-chrome';
 const r=cp.spawnSync(bin,['--headless=new','--no-sandbox','--disable-gpu','--disable-dev-shm-usage','--disable-background-networking','--disable-default-apps','--disable-sync','--no-first-run','--disable-component-update','--user-data-dir='+profile,'--window-size=1000,700','--virtual-time-budget=2500','--dump-dom','file://'+file],{encoding:'utf8',timeout:25000,maxBuffer:10*1024*1024});
 if(r.error||r.status!==0)throw new Error(String(r.error||r.stderr));
 const result=r.stdout.match(/<div id="results">([^<]*)<\/div>/);
 console.log(result?result[1]:'fixture did not emit results');
 assert.ok(result&&result[1].includes('FIXTURE_12_OF_12'),'all DOM checks must pass');
 console.log('12 actual Chromium DOM checks passed');
}finally{fs.rmSync(root,{recursive:true,force:true});}
