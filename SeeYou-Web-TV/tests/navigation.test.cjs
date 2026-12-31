/* Real Chromium on an original local TV catalog fixture, no external requests/streams. */
const fs=require('node:fs'),os=require('node:os'),path=require('node:path'),cp=require('node:child_process'),assert=require('node:assert/strict');
const dir=fs.mkdtempSync(path.join(os.tmpdir(),'webtv-'));const fixture=path.join(dir,'fixture.html');
const read=n=>fs.readFileSync(path.join(__dirname,'../app/src/main/assets',n),'utf8').replace(/<\/script/gi,'<\\/script');
fs.writeFileSync(fixture,`<!doctype html><html><head><meta charset=utf-8><style>
body{margin:0;background:#172134;color:white;font:20px sans-serif}header{position:sticky;top:0;background:#132035;z-index:3;padding:10px}nav{display:flex;gap:14px}button{border:0;background:#2b5279;color:white;padding:12px;font-size:18px}main{padding:20px}section{margin-bottom:26px}h2{margin:12px 0}.rail{display:flex;gap:14px;overflow-x:auto;scrollbar-width:none;width:100%;padding:6px}.card{flex:0 0 220px;height:110px}.lower .card{height:110px}#ad{background:orange}#dialog{position:fixed;inset:80px 100px;background:#202b3b;z-index:6;padding:30px}#dialog[hidden]{display:none}
</style><script>${read('tv-navigation.js')}</script><script>${read('ad-cosmetic.js')}</script></head>
<body><header><nav><button id="home">Início</button><button id="series">Séries</button><button id="movies">Filmes</button><button id="search">Buscar</button></nav></header>
<main><section><h2 class="text-base" style="font-size:16px">Catálogo de teste</h2><div id="row" class="rail">${Array.from({length:14},(_,i)=>'<button class="card" id="card'+i+'">Cartão '+i+'</button>').join('')}</div></section>
<section class="lower"><h2>Próxima fileira</h2><div class="rail" id="second">${Array.from({length:8},(_,i)=>'<button class="card" id="lower'+i+'">Item '+i+'</button>').join('')}</div></section>
<section><h2>Pesquisar conteúdo</h2><input id="query" type="text"><button id="done">Confirmar</button></section>
<div id="ad" class="adsbygoogle">Anúncio de teste</div><div id="normal">Conteúdo normal</div></main>
<div id="dialog" role="dialog" aria-modal="true" hidden><button id="close" aria-label="Fechar">Fechar</button><button id="action">Confirmar opção</button></div>
<script>window.activations=0;document.getElementById('movies').onclick=()=>{window.activations++;document.getElementById('dialog').hidden=false};document.getElementById('close').onclick=()=>{document.getElementById('dialog').hidden=true;document.getElementById('movies').focus()};document.getElementById('card0').onclick=()=>window.activations++;</script>
</body></html>`);
let chrome;
const delay=ms=>new Promise(r=>setTimeout(r,ms));
async function run(){
 chrome=cp.spawn(process.env.CHROMIUM_PATH||'chromium',['--headless=new','--no-sandbox','--disable-gpu','--disable-dev-shm-usage','--disable-background-networking','--remote-debugging-pipe','--no-first-run','--user-data-dir='+path.join(dir,'profile'),'--window-size=1000,720','about:blank'],{stdio:['ignore','ignore','pipe','pipe','pipe']});
 let stderr='';chrome.stderr.on('data',c=>{stderr=(stderr+c.toString()).slice(-3000)});chrome.on('exit',(code,signal)=>{if(code!==null&&code!==0)console.error('Chrome exit',code,signal,stderr)});
 let seq=0,buf='',sid,pending=new Map();
 chrome.stdio[4].on('data',c=>{buf+=c.toString();let pos;while((pos=buf.indexOf('\0'))>=0){let line=buf.slice(0,pos);buf=buf.slice(pos+1);if(!line)continue;let m=JSON.parse(line);if(m.id&&pending.has(m.id)){let p=pending.get(m.id);pending.delete(m.id);m.error?p.reject(Error(JSON.stringify(m.error))):p.resolve(m.result);}}});
 const call=(method,params={},session=sid)=>new Promise((resolve,reject)=>{let id=++seq,p={id,method,params};if(session)p.sessionId=session;pending.set(id,{resolve,reject});chrome.stdio[3].write(JSON.stringify(p)+'\0');setTimeout(()=>{if(pending.delete(id))reject(Error('CDP timeout '+method));},30000).unref();});
 const target=await call('Target.createTarget',{url:'about:blank'},null);sid=(await call('Target.attachToTarget',{targetId:target.targetId,flatten:true},null)).sessionId;
 await call('Page.enable');await call('Runtime.enable');
 await call('Emulation.setDeviceMetricsOverride',{width:1000,height:720,deviceScaleFactor:1,mobile:false});
 await call('Page.navigate',{url:'file://'+fixture});
 const evaluate=async expression=>{let r=await call('Runtime.evaluate',{expression,returnByValue:true,awaitPromise:true});if(r.exceptionDetails)throw Error(JSON.stringify(r.exceptionDetails));return r.result.value;};
 const active=()=>evaluate('document.activeElement?.id');
 const until=async(fn,label)=>{for(let i=0;i<80;i++){if(await fn())return;await delay(60);}throw Error('timeout '+label+' active='+await active());};
 let passed=0;const eq=async(value,label)=>{assert.equal(await active(),value,label);passed++;};
 const key=async k=>{const c={ArrowLeft:37,ArrowUp:38,ArrowRight:39,ArrowDown:40,Enter:13}[k];const p={key:k,code:k,windowsVirtualKeyCode:c,nativeVirtualKeyCode:c};await call('Input.dispatchKeyEvent',{...p,type:'rawKeyDown'});await call('Input.dispatchKeyEvent',{...p,type:'keyUp'});await delay(85);};
 await until(async()=>await active()==='home','initial upper menu');passed++;
 await key('ArrowRight');await eq('series','right menu');
 await key('ArrowRight');await eq('movies','right menu 2');
 await key('Enter');assert.equal(await evaluate('window.activations'),1,'native Enter exactly once');passed++;
 await eq('close','modal focus enters automatically');
 await key('ArrowRight');await eq('action','modal right');
 assert.ok(await evaluate('window.__webtvBack()'));await eq('movies','back closes dialog');
 await evaluate('document.getElementById("home").focus()');
 await key('ArrowDown');await eq('card0','menu to first row');
 await key('Enter');assert.equal(await evaluate('window.activations'),2,'card activation');passed++;
 for(let i=1;i<=7;i++){await key('ArrowRight');await eq('card'+i,'horizontal step '+i);}
 assert.ok(await evaluate('document.getElementById("row").scrollLeft>0'),'real horizontal scrolling');passed++;
 await key('ArrowLeft');await eq('card6','left after scroll');
 await key('ArrowDown');assert.match(await active(),/^lower\d+$/,'vertical to next rail');passed++;
 await evaluate('document.getElementById("query").focus();document.getElementById("query").value="abc";document.getElementById("query").setSelectionRange(3,3)');
 await key('ArrowLeft');await eq('query','text field does not lose focus');assert.equal(await evaluate('document.getElementById("query").selectionStart'),2);passed++;
 assert.equal(await evaluate('getComputedStyle(document.getElementById("ad")).display'),'none');passed++;
 assert.notEqual(await evaluate('getComputedStyle(document.getElementById("normal")).display'),'none');passed++;
 assert.equal(await evaluate('window.__webtvMediaPlaying()'),false);passed++;
 assert.equal(await evaluate('getComputedStyle(document.querySelector("header button")).fontSize'),'25px','top menu enlarged');passed++;
 assert.equal(await evaluate('getComputedStyle(document.querySelector("h2.text-base")).fontSize'),'18px','section titles mildly increased');passed++;
 assert.equal(await evaluate('getComputedStyle(document.getElementById("row")).scrollbarWidth'),'thin','visible carousel thumb');passed++;
 assert.match(await evaluate('getComputedStyle(document.getElementById("row")).scrollbarColor'),/70, 165, 240/,'blue proportional thumb');passed++;
 await evaluate(`document.getElementById('normal').innerHTML='<button><span id="meta" class="block text-xs truncate" style="font-size:12px">Metadata</span><span id="label" class="line-clamp-2 text-[10px]" style="font-size:10px">Label</span></button>'`);
 assert.equal(await evaluate('getComputedStyle(document.getElementById("meta")).fontSize'),'14px');passed++;
 assert.equal(await evaluate('getComputedStyle(document.getElementById("label")).fontSize'),'12px');passed++;
 const guide=await evaluate(`(async()=>{
   location.hash='/live';
   document.body.innerHTML='<div class="overflow-y-auto" style="height:420px;overflow-y:auto">'+
     Array.from({length:1500},(_,i)=>'<div role="button" class="group" tabindex="0" style="height:76px" id="ch'+i+'">'+i+'</div>').join('')+'</div>';
   await new Promise(requestAnimationFrame);
   document.getElementById('ch0').focus();
   const key=(type,repeat=false)=>document.activeElement.dispatchEvent(new KeyboardEvent(type,{key:'ArrowDown',bubbles:true,cancelable:true,repeat}));
   const query=document.querySelectorAll.bind(document);let scans=0;
   document.querySelectorAll=(...args)=>{scans++;return query(...args)};
   for(let i=0;i<30;i++)key('keydown');
   const first=document.activeElement.id;
   await new Promise(r=>setTimeout(r,90));
   for(let i=0;i<60;i++)key('keydown',true);
   await new Promise(requestAnimationFrame);
   const held=document.activeElement.id;
   key('keyup');
   await new Promise(requestAnimationFrame);
   const rect=document.activeElement.getBoundingClientRect();
   return [first,held,document.activeElement.id,scans,rect.bottom<=421];
 })()`);
 assert.equal(guide[0],'ch30');assert.ok(['ch31','ch32'].includes(guide[1]));
 assert.equal(guide[2],guide[1]);assert.ok(guide[3]<=1);assert.ok(guide[4]);passed+=5;
 const extra=await evaluate(`(async()=>{
   const frame=()=>new Promise(requestAnimationFrame);
   const press=k=>document.activeElement.dispatchEvent(new KeyboardEvent('keydown',{key:k,bubbles:true,cancelable:true}));
   document.body.innerHTML='<main class="overflow-y-auto" style="height:400px;overflow:auto"><section>'+
     Array.from({length:2500},(_,i)=>'<div role="button" class="group" tabindex="0" style="height:70px" id="nested'+i+'"><button>Guia</button></div>').join('')+'</section></main>';
   await frame();
   document.querySelector('.group button').focus();
   let reads=0;const old=Element.prototype.getBoundingClientRect;
   Element.prototype.getBoundingClientRect=function(){reads++;return old.call(this)};
   press('ArrowDown');const nested=document.activeElement.id;
   press('ArrowRight');const bounded=reads<200;
   Element.prototype.getBoundingClientRect=old;
   location.hash='/movie';
   document.body.innerHTML='<button id="start">Assistir</button><button id="audio">Dublado</button><div data-player style="width:560px;height:300px"><video style="width:560px;height:280px"></video><button>Configurações</button></div>';
   await frame();
   const audio=document.getElementById('audio');audio.focus();audio.click();
   const video=document.querySelector('video');
   Object.defineProperties(video,{paused:{value:false},duration:{value:120},readyState:{value:4}});video.dispatchEvent(new Event('playing'));await frame();
   const audioAlone=!document.querySelector('[data-tv-screen]');
   document.getElementById('start').click();audio.click();video.dispatchEvent(new Event('playing'));await frame();
   const full=document.querySelector('[data-tv-screen]')?.clientWidth===innerWidth;
   const back=window.__webtvBack()&&document.activeElement===audio;
   document.getElementById('start').click();audio.click();
   document.querySelector('[data-player]').innerHTML='<iframe src="about:blank#movie" style="width:550px;height:280px"></iframe>';
   await new Promise(r=>setTimeout(r,2500));
   const embedded=!!document.querySelector('[data-tv-screen]');
   window.__webtvBack();
   return [nested,bounded,audioAlone,full,back,embedded,!document.querySelector('[data-tv-screen]')];
 })()`);
 assert.deepEqual(extra,['nested1',true,true,true,true,true,true]);passed+=7;
 const check=await evaluate(`(async()=>{
   const tick=()=>new Promise(requestAnimationFrame);
   const key=k=>document.activeElement.dispatchEvent(new KeyboardEvent('keydown',{key:k,bubbles:true,cancelable:true}));
   location.hash='/live';
   document.body.innerHTML='<nav><button>Ao vivo</button></nav><div style="display:flex"><aside class="overflow-y-auto" style="overflow:auto;height:240px;width:260px"><button class="text-left" id="c1">Filmes</button><button class="text-left" id="c2">Esportes</button></aside><div class="overflow-y-auto" style="height:240px;overflow:auto;flex:1">'+
     Array.from({length:55},(_,i)=>'<div role="button" class="group" tabindex="0" style="height:68px" id="r'+i+'">Canal '+i+'</div>').join('')+'</div></div>';
   let clicks=0;
   function notice(title){
     const overlay=document.createElement('div');overlay.className='fixed inset-0';
     overlay.innerHTML='<div><h2>'+title+'</h2><button>Entendi</button></div>';
     overlay.querySelector('button').onclick=()=>{clicks++;overlay.remove()};
     document.body.append(overlay);return overlay;
   }
   const other=notice('Outra mensagem'),maintenance=notice('Canais em Manutenção');
   await tick();await tick();
   const dismissed=clicks===1&&other.isConnected&&!maintenance.isConnected;other.remove();
   await tick();await tick();const restored=document.activeElement.id;
   document.getElementById('c1').focus();key('ArrowDown');key('ArrowRight');
   const first=document.activeElement.id;
   for(let i=0;i<20;i++)key('ArrowDown');
   key('ArrowLeft');const cat=document.activeElement.id;
   key('ArrowRight');const row=document.activeElement.id;
   location.hash='/explore';
   document.body.innerHTML='<button id="card">Filme</button>';
   await tick();document.querySelector('#card').focus();
   const dlg=document.createElement('div');dlg.setAttribute('role','dialog');
   dlg.innerHTML='<button title="Episódios" id="eps">Episódios</button><button id="watch"><span>Assistir</span></button><video width="400" height="220"></video>';
   document.body.append(dlg);await tick();await tick();
   const chosen=document.activeElement.id;
   dlg.querySelector('#eps').click();dlg.querySelector('video').dispatchEvent(new Event('playing'));await tick();
   const safe=!document.querySelector('[data-tv-screen]');
   dlg.querySelector('#watch span').click();dlg.remove();
   document.body.innerHTML='<div data-player><video width="440" height="260"></video></div>';
   await tick();const movie=document.querySelector('video');Object.defineProperties(movie,{paused:{value:false},duration:{value:120},readyState:{value:4}});movie.dispatchEvent(new Event('playing'));await tick();await tick();
   const started=!!document.querySelector('[data-tv-screen]');window.__webtvBack();
   return [dismissed,restored,first,cat,row,chosen,safe,started];
 })()`);
 assert.deepEqual(check,[true,'r0','r0','c2','r20','watch',true,true]);passed+=8;
 console.log('PASS '+passed+' real Chromium keyboard, scroll, modal, ad and idle checks');
}
run().catch(e=>{console.error(e);process.exitCode=1}).finally(()=>{if(chrome)chrome.kill('SIGKILL');fs.rmSync(dir,{recursive:true,force:true});});
