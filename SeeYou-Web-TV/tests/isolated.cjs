// Run with node tests/isolated.cjs. Simulated DOM, no device timings or network.
const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const events={},frames=[],attrs=new Set(),location={pathname:'/',hash:''};
const addEventListener=(type,listener)=>(events[type]??=[]).push(listener);
const emit=(type,event={})=>events[type].forEach(cb=>cb(event));
const root={setAttribute:k=>attrs.add(k),removeAttribute:k=>attrs.delete(k),hasAttribute:k=>attrs.has(k)};
const document={readyState:'loading',addEventListener,querySelectorAll:()=>[],elementFromPoint:()=>video};
const ctx={location,document,addEventListener,performance,innerWidth:1280,innerHeight:720,getComputedStyle:()=>({}),
requestAnimationFrame:f=>frames.push(f),cancelAnimationFrame(){},clearTimeout(){},setTimeout(){return 1}};
ctx.window=ctx.top=ctx;
vm.runInNewContext(fs.readFileSync(__dirname+'/../app/src/main/assets/tv-navigation.js','utf8'),ctx);
document.documentElement=root;
let reads=0;
const rect=()=>{reads++;return {top:0,bottom:240,left:0,right:440,width:440,height:240}};
const box={closest:()=>box,contains:()=>true,getBoundingClientRect:rect};
const rows=Array.from({length:1500},(_,i)=>({parentElement:box,isConnected:true,tabIndex:0,
  matches:s=>s.startsWith('[role=button]'),closest(s){return s.startsWith('[role=button]')?this:null},
  getAttribute:()=>null,getClientRects:()=>[1],getBoundingClientRect:rect,focus(){document.activeElement=this}}));
rows.forEach((r,i)=>r.nextElementSibling=rows[i+1]);
for(const route of ['/live','/live-tv','/ao-vivo','/canais','/#/live']){
  [location.pathname,location.hash='']=route.split(/(?=#)/);emit('hashchange');
  assert(attrs.has('data-tv-live'),route);
  document.activeElement=rows[0];reads=0;
  for(let i=0;i<30;i++)emit('keydown',{key:'ArrowDown',preventDefault(){},stopImmediatePropagation(){}});
  assert.equal(document.activeElement,rows[30]);assert(reads<=60);
  console.log(route,reads,'rect calls in 30 taps');
}
location.pathname='/serie';location.hash='';emit('hashchange');assert(!attrs.has('data-tv-live'));
function click(textContent){
  const btn={textContent,getAttribute:()=>null,matches:()=>false,closest:()=>null};
  emit('click',{target:{closest:()=>btn}});
}
let video;
function play(duration){
  video={tagName:'VIDEO',duration,isConnected:true,clientWidth:440,closest:()=>null,getAttribute:()=>null,
   focus(){},setAttribute(){},removeAttribute(){},getBoundingClientRect:rect};
  emit('playing',{target:video});return attrs.has('data-tv-cinema');
}
click('Episódios');assert(!play(3600));
click('Assistir agora');click('Dublado');assert(!play(3));assert(play(3600));assert(ctx.__webtvBack());assert(!play(3600));
click('Assistir T1 E1');click('Episódios');assert(!play(1800));
click('Assistir (Legendado)');assert(play(1800));assert(ctx.__webtvBack());
console.log('PASS preview, main playback, back and episode selection');
