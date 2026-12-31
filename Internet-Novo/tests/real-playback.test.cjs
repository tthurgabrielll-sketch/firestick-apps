/* Actual video decoding and trusted clicks, no external media or real account. */
const fs=require('node:fs'), http=require('node:http'), path=require('node:path'), cp=require('node:child_process'), os=require('node:os'), assert=require('node:assert/strict');
const assets=path.join(__dirname,'../app/src/main/assets');
const dir=fs.mkdtempSync(path.join(os.tmpdir(),'internet-play-'));
const file=path.join(assets,'playback-test.mp4'), fragment=path.join(__dirname,'fixtures/playback-fragment.mp4');
const clip=fs.readFileSync(file),frag=fs.readFileSync(fragment);
const css=fs.readFileSync(path.join(assets,'cosmetic.js'),'utf8');
const guard=fs.readFileSync(path.join(assets,'protection.js'),'utf8');
const playback=fs.readFileSync(path.join(assets,'player-fullscreen.js'),'utf8');
const page=fs.readFileSync(path.join(assets,'playback-test.html'),'utf8');
const embed='<script>'+playback+'();</script><script>'+guard+'</script><script>'+css+'</script>';
let requests=0,ranges=0,mseRequests=0;
function serveBytes(req,res,bytes){
  const m=/^bytes=(\d+)-(\d*)$/.exec(req.headers.range||'');let start=0,end=bytes.length-1;
  const h={'Content-Type':'video/mp4','Accept-Ranges':'bytes','Cache-Control':'no-store'};
  if(m){start=Number(m[1]);if(m[2])end=Math.min(end,Number(m[2]));if(start>=bytes.length||end<start){res.writeHead(416);res.end();return;}h['Content-Range']='bytes '+start+'-'+end+'/'+bytes.length;ranges++;}
  h['Content-Length']=end-start+1;requests++;
  setTimeout(()=>{res.writeHead(m?206:200,h);res.end(bytes.subarray(start,end+1));},90);
}
function html(req,res,mse=false){
  let h=page.replace('<title>Teste de reprodução</title>','<title>Teste de reprodução</title>'+embed);
  if(mse){
    h=h.replace('src="/playback-test.mp4"','')
      .replace('</script></body>', '</script><script>(function(){var v=document.getElementById("clip");if(!window.MediaSource)throw Error("No MSE");var ms=new MediaSource();v.src=URL.createObjectURL(ms);ms.addEventListener("sourceopen",async function(){if(ms.sourceBuffers.length)return;var b=ms.addSourceBuffer(\'video/mp4; codecs="avc1.42C01E"\');var r=await fetch("/fragment.mp4");b.addEventListener("updateend",function(){if(ms.readyState==="open")ms.endOfStream();},{once:true});b.appendBuffer(await r.arrayBuffer());});})();</script></body>');
  }
  h=h.replace('</body>', '<style>video{object-fit:cover!important;object-position:top!important}</style><div class="ad-overlay" id="fixture-ad">Chillbet</div><script>setInterval(function(){if(parent!==window)parent.postMessage({test:window.__internetPlaybackTest(),full:!!document.fullscreenElement,fit:getComputedStyle(document.getElementById("clip")).objectFit,ad:getComputedStyle(document.getElementById("fixture-ad")).display},"*");},150);</script></body>');
  res.writeHead(200,{'Content-Type':'text/html; charset=utf-8'});res.end(h);
}
const frame=http.createServer((req,res)=>{
  if(req.url==='/playback-test.mp4')return serveBytes(req,res,clip);
  if(req.url==='/fragment.mp4'){mseRequests++;return serveBytes(req,res,frag);}
  return html(req,res,req.url==='/mse');
});
let framePort;
const main=http.createServer((req,res)=>{
  if(req.url==='/playback-test.mp4')return serveBytes(req,res,clip);
  if(req.url==='/fragment.mp4'){mseRequests++;return serveBytes(req,res,frag);}
  if(req.url==='/cross'){
    res.writeHead(200,{'Content-Type':'text/html; charset=utf-8'});
    return res.end('<style>body{margin:0;background:#000}iframe{width:100vw;height:100vh;border:0}</style><iframe src="http://127.0.0.1:'+framePort+'/frame" allow="fullscreen; autoplay" allowfullscreen></iframe><script>window.addEventListener("message",e=>{window.frameState=e.data;});</script>');
  }
  return html(req,res,req.url==='/mse');
});
const delay=ms=>new Promise(r=>setTimeout(r,ms));
const listen=s=>new Promise(r=>s.listen(0,'127.0.0.1',()=>r(s.address().port)));
let chrome;
async function run(){
  framePort=await listen(frame);const port=await listen(main);
  chrome=cp.spawn(process.env.CHROMIUM_PATH||'google-chrome',['--headless=new','--no-sandbox','--disable-gpu','--disable-dev-shm-usage','--disable-background-networking','--remote-debugging-pipe','--no-first-run','--user-data-dir='+path.join(dir,'profile'),'--window-size=1000,700','about:blank'],{stdio:['ignore','ignore','pipe','pipe','pipe']});
  let seq=0,buffer='',pending=new Map(),sid;
  chrome.stderr.on('data',()=>{});
  chrome.stdio[4].on('data',chunk=>{buffer+=chunk.toString();let pos;while((pos=buffer.indexOf('\0'))>=0){let row=buffer.slice(0,pos);buffer=buffer.slice(pos+1);if(!row)continue;let msg=JSON.parse(row);if(msg.id&&pending.has(msg.id)){let p=pending.get(msg.id);pending.delete(msg.id);if(msg.error)p.reject(Error(JSON.stringify(msg.error)));else p.resolve(msg.result);}}});
  function call(method,params={},session=sid){
    return new Promise((resolve,reject)=>{const id=++seq;pending.set(id,{resolve,reject});const packet={id,method,params};if(session)packet.sessionId=session;chrome.stdio[3].write(JSON.stringify(packet)+'\0');setTimeout(()=>{if(pending.delete(id))reject(Error('CDP timeout: '+method));},15000).unref();});
  }
  const target=await call('Target.createTarget',{url:'about:blank'},null);
  sid=(await call('Target.attachToTarget',{targetId:target.targetId,flatten:true},null)).sessionId;
  await call('Page.enable');await call('Runtime.enable');
  await call('Emulation.setDeviceMetricsOverride',{width:1000,height:700,deviceScaleFactor:1,mobile:false});
  async function evaluate(expression){let r=await call('Runtime.evaluate',{expression,returnByValue:true,awaitPromise:true});if(r.exceptionDetails)throw Error(JSON.stringify(r.exceptionDetails));return r.result.value;}
  async function until(check,label,timeout=12000){const stop=Date.now()+timeout;while(Date.now()<stop){let value=await check();if(value)return value;await delay(120);}throw Error('Timeout: '+label);}
  async function click(x,y,count){await call('Input.dispatchMouseEvent',{type:'mousePressed',x,y,button:'left',buttons:1,clickCount:count});await delay(40);await call('Input.dispatchMouseEvent',{type:'mouseReleased',x,y,button:'left',buttons:0,clickCount:count});}
  async function playCase(name,url,cross){
    await call('Page.navigate',{url:'http://127.0.0.1:'+port+url});
    const expr=cross?'window.frameState&&window.frameState.test':'window.__internetPlaybackTest&&window.__internetPlaybackTest()';
    await until(async()=>{let v=await evaluate(expr);return v&&v.ready>=1;},name+' metadata');
    let xy=cross?[500,350]:await evaluate('(function(){let r=document.getElementById("start").getBoundingClientRect();return [r.left+r.width/2,r.top+r.height/2]})()');
    const start=Date.now();
    await click(xy[0],xy[1],1);await delay(140);await click(xy[0],xy[1],2);
    let first=await until(async()=>{let v=await evaluate(expr);return v&&!v.paused&&v.time>=0.45&&v.error===0?v:null;},name+' actual playback');
    await delay(1250);let next=await evaluate(expr);
    assert.ok(!next.paused&&next.error===0&&next.time>first.time+0.65,name+' playhead actually advances');
    let full=await evaluate('!!document.fullscreenElement'+(cross?'||!!(window.frameState&&window.frameState.full)':''));
    assert.ok(full,name+' actual fullscreen after two trusted clicks');
    const fit=await evaluate(cross?'window.frameState&&window.frameState.fit':'getComputedStyle(document.getElementById("clip")).objectFit');
    assert.equal(fit,'contain',name+' preserve full video instead of cropping');
    const ad=await evaluate(cross?'window.frameState&&window.frameState.ad':'getComputedStyle(document.getElementById("fixture-ad")).display');
    assert.equal(ad,'none',name+' ad still filtered');
    console.log('REAL_PLAYBACK '+name+' pass: time '+first.time.toFixed(2)+' -> '+next.time.toFixed(2)+'s, start '+(Date.now()-start)+'ms, fullscreen='+full+', frames='+next.frames);
    await evaluate('document.fullscreenElement?document.exitFullscreen().catch(()=>{}):Promise.resolve()');
  }
  await playCase('progressive','/normal',false);
  await playCase('cross-origin iframe','/cross',true);
  await playCase('MSE fragmented MP4','/mse',false);
  assert.ok(requests>=3&&ranges>=1&&mseRequests>=1,'real HTTP and range requests observed');
  console.log('REAL_PLAYBACK requests='+requests+' ranges='+ranges+' mse='+mseRequests+' ALL_3_PASSED');
}
run().catch(e=>{console.error(e);process.exitCode=1;}).finally(()=>{if(chrome)chrome.kill('SIGKILL');main.close();frame.close();fs.rmSync(dir,{recursive:true,force:true});});
