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
#nested{position:absolute;left:20px;top:465px;width:330px;height:140px;border:0}
.residual{width:210px;height:35px;background:black;position:absolute;left:770px;}#blackbar{top:12px}#latebar{top:55px}#orphan{top:98px}#normalbar{width:180px;height:35px;position:absolute;left:770px;top:145px}#playerwrap{position:absolute;left:770px;top:195px;width:210px}#playerwrap video{width:180px;height:90px}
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
<div id="blackbar" class="overlay residual"><a id="barcreative" href="https://chillbet.example.test/"></a><button id="barclose">×</button></div>
<div id="latebar" class="overlay residual"><a href="https://chillbet.example.test/"></a></div>
<div id="normalbar" class="overlay"><button>X</button></div>
<div id="playerwrap" class="overlay"><video preload="none"></video><button>X</button><a id="extraad" href="https://chillbet.example.test/">Chillbet</a></div>
<div id="orphan" class="residual"><button class="ad-close">×</button></div>
<iframe id="nested" allowfullscreen srcdoc="<video id='inside' style='width:300px;height:130px'></video>"></iframe>
<div id="animation"></div><div id="results">PENDING</div>
<script>${cosmetic}</script>
<script>
const fullscreen=${fullscreen};
const v=document.getElementById('video'), f=document.getElementById('frame');
let videoCalled=0,frameCalled=0,playCalled=0,paused=true,nestedPlay=0,nestedFull=0;
Object.defineProperty(v,"paused",{get:()=>paused});
v.play=function(){playCalled++;paused=false;return Promise.resolve()};
v.requestFullscreen=function(){videoCalled++;return Promise.resolve()};
f.requestFullscreen=function(){frameCalled++;return Promise.resolve()};
setTimeout(function(){
 let late=document.createElement('a');late.id='late';late.href='https://t.me/test';late.textContent='GANHE R$ 20 EM BÔNUS Entre no Telegram';
 document.body.appendChild(late);
},150);
setTimeout(function(){
 let a=document.getElementById('latebar'),x=document.createElement('button');x.textContent='×';a.appendChild(x);
},1000);
let before=0;
setTimeout(function(){
 before=window.__internetCosmeticStats().inspected;
 const anim=document.getElementById('animation');
 for(let i=0;i<200;i++)anim.style.transform='translateX('+i+'px)';
},2100);
setTimeout(function(){
 let r=v.getBoundingClientRect(),fr=f.getBoundingClientRect();
 let result=fullscreen((r.left+r.width/2)/innerWidth,(r.top+r.height/2)/innerHeight);
 let frameResult=fullscreen((fr.left+fr.width/2)/innerWidth,(fr.top+fr.height/2)/innerHeight);
 let initialPlay=playCalled;fullscreen((r.left+r.width/2)/innerWidth,(r.top+r.height/2)/innerHeight);
 let nested=document.getElementById('nested'),inside=nested.contentDocument.getElementById('inside');
 Object.defineProperty(inside,'paused',{get:()=>true});inside.play=function(){nestedPlay++;return Promise.resolve()};
 inside.requestFullscreen=function(){nestedFull++;return Promise.resolve()};
 let nr=nested.getBoundingClientRect(), nestedResult=fullscreen((nr.left+nr.width/2)/innerWidth,(nr.top+nr.height/2)/innerHeight);
 let hidden=id=>getComputedStyle(document.getElementById(id)).display==='none';
 let checks=[
 ['known banner',hidden('promo')],['gambling link',hidden('affiliate')],['ordinary Telegram preserved',!hidden('telegram')],
 ['real challenge preserved',!hidden('legit')],['ambiguous QR preserved with warning',!hidden('qr')&&!!document.getElementById('__internetQrWarning')],
 ['ad-context QR hidden',hidden('adqr')],['dynamic promo hidden',hidden('late')],
 ['brand overlay hidden',hidden('brand')],['brand QR hidden',hidden('brandqr')],['editorial retained',!hidden('editorial')],
 ['video fullscreen',result==='fullscreen-requested'&&videoCalled===2],
 ['paused video starts',initialPlay===1],['playing video not toggled or played twice',playCalled===1],
 ['video fit contain',getComputedStyle(v).objectFit==='contain'],
 ['contained video starts in same-origin iframe',nestedResult==='fullscreen-requested'&&nestedPlay===1&&nestedFull===1],
 ['black residual bar and X removed',hidden('blackbar')],
 ['late residual bar removed',hidden('latebar')],
 ['standalone named ad-close bar removed',hidden('orphan')],
 ['normal close retained',!hidden('normalbar')],
 ['player with ad and close retained',!hidden('playerwrap')&&hidden('extraad')],
 ['animation did not trigger broad rescans',window.__internetCosmeticStats().inspected-before<10],
 ['allowed frame fullscreen',frameResult==='fullscreen-requested'&&frameCalled===1]];
 document.getElementById('results').textContent='FIXTURE_'+checks.filter(c=>c[1]).length+'_OF_'+checks.length+' '+JSON.stringify(checks);
},3800);
</script></body>`);
try{
 const bin=process.env.CHROMIUM_PATH||'/usr/bin/google-chrome';
 const r=cp.spawnSync(bin,['--headless=new','--no-sandbox','--disable-gpu','--disable-dev-shm-usage','--disable-background-networking','--disable-default-apps','--disable-sync','--no-first-run','--disable-component-update','--user-data-dir='+profile,'--window-size=1000,700','--virtual-time-budget=5000','--dump-dom','file://'+file],{encoding:'utf8',timeout:25000,maxBuffer:10*1024*1024});
 if(r.error||r.status!==0)throw new Error(String(r.error||r.stderr));
 const result=r.stdout.match(/<div id="results">([^<]*)<\/div>/);
 console.log(result?result[1]:'fixture did not emit results');
 assert.ok(result&&result[1].includes('FIXTURE_22_OF_22'),'all DOM checks must pass');
 console.log('22 actual Chromium DOM checks passed');
}finally{fs.rmSync(root,{recursive:true,force:true});}
