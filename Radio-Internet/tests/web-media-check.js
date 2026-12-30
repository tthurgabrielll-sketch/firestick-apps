const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const script = fs.readFileSync(path.join(__dirname, '../internet/assets/firetv-media.js'), 'utf8');
function page(media = [], frames = []) {
  const doc = {title: 'Teste local', querySelectorAll: q => q === 'video,audio' ? media : frames};
  for (const m of media) m.ownerDocument = doc;
  return doc;
}
function player({paused=true, ranges=[[0,120]], time=15, duration=120, width=500}={}) {
  return {paused, ended:false, readyState:4, currentSrc:'local', currentTime:time, duration,
    playbackRate:1, seekable:{length:ranges.length,start:i=>ranges[i][0],end:i=>ranges[i][1]},
    getBoundingClientRect:()=>({width,height:250}),
    play(){this.paused=false; return Promise.resolve();},pause(){this.paused=true;}};
}
const p = player({paused:false}), other=player({width:1000});
const document=page([other,p]);
const ctx=vm.createContext({document, window:{}});
const run=(action,value=0)=>vm.runInContext(script+'('+JSON.stringify(action)+','+value+')',ctx);
assert.equal(run('state').playing,true); assert.equal(run('state').position,15000);
assert.equal(run('pause').playing,false); assert.equal(p.paused,true);
assert.equal(run('play').playing,true); assert.equal(p.paused,false);
assert.equal(run('seek',40000).position,40000);
assert.equal(run('forward').position,50000);
assert.equal(run('rewind').position,40000);
assert.equal(run('seek',-10000).position,0);
assert.equal(run('seek',200000).position,120000);
const live=player({paused:false,ranges:[],duration:Infinity});
ctx.document=page([live]); assert.equal(run('state').seekable,false);
assert.equal(run('seek',50000).position,15000);
const nested=player({ranges:[[0,5],[10,60]],time:2,paused:false});
ctx.document=page([], [{get contentDocument(){throw Error('cross-origin');}},{contentDocument:page([nested])}]);
assert.equal(run('seek',8000).position,10000);
ctx.document=page(); assert.equal(run('state'),null);
console.log('PASS: 14 native WebView media-control assertions');
