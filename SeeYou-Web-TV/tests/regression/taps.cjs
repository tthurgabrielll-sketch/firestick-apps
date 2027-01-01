// Deterministic guide scheduler test. No DOM rendering or device timing.
const assert=require('node:assert/strict'),fs=require('node:fs');
const src=fs.readFileSync(process.argv[2]||'app/src/main/assets/tv-navigation.js','utf8');
function part(a,b){
  const start=src.indexOf(a),end=src.indexOf(b,start+1);
  assert(start>=0&&end>start,a);
  return src.slice(start,end);
}
let now=1000,id=0,updates=0,clicked=[],timers=new Map();
function advance(ms){
  const end=now+ms;
  while(timers.size){
    const [key,{at,fn}]=[...timers].sort((a,b)=>a[1].at-b[1].at)[0];
    if(at>end)break;
    now=at;timers.delete(key);fn();
  }
  now=end;
}
const events={},document={addEventListener:(k,f)=>events[k]=f};
const box={isConnected:true,contains:e=>rows.includes(e),querySelectorAll:()=>rows,
  scrollTop:0,scrollHeight:6500,clientHeight:500,setAttribute(){},removeAttribute(){},
  getBoundingClientRect:()=>({top:0,bottom:500})};
const rows=Array.from({length:100},(_,i)=>({i,isConnected:true,tabIndex:0,
  closest:s=>s.includes('overflow-y-auto')?box:rows[i],
  matches:s=>s.includes('[role=button]'),getAttribute:()=>null,getClientRects:()=>[1],
  classList:{add(){},remove(){}},getBoundingClientRect:()=>({top:i*65-box.scrollTop,bottom:(i+1)*65-box.scrollTop,height:65}),
  focus(){updates++;document.activeElement=this},click(){clicked.push(i)}
}));
document.activeElement=rows[1];
const env={document,channel:null,channelMemory:null,performance:{now:()=>now},FAST_TV:true,screenNode:null,innerHeight:720,
  doc:()=>({hasAttribute:()=>true}),modal:()=>null,textInput:()=>false,active:()=>document.activeElement,
  getComputedStyle:()=>({visibility:'visible'}),clearTimeout:k=>timers.delete(k),
  setTimeout:(fn,ms)=>{timers.set(++id,{at:now+ms,fn});return id}};
const cursor=Function(...Object.keys(env),'let consumedEnter=false;'+
  part('let heldSince=', 'function invalidateGuide')+
  part('function stopRepeat(', "addEventListener('blur',()=>stopRepeat")+
  part("document.addEventListener('keydown',ev=>", 'window.__webtvBack=')+
  'return ()=>fastRow;')(...Object.values(env));
function press(key,ms=20){
  const e={key,preventDefault(){},stopImmediatePropagation(){}};
  events.keydown(e);advance(ms);events.keyup(e);advance(25);
}
for(let i=0;i<10;i++)press('ArrowDown');
advance(200);
console.log({row:document.activeElement.i,updates});
assert.equal(document.activeElement.i,11);
assert.equal(updates,2);
press('ArrowDown');press('ArrowDown');press('Enter');advance(250);
assert.deepEqual(clicked,[13]);
press('ArrowDown',1500);
assert(!cursor()&&document.activeElement.i>20);
const last=document.activeElement.i;
advance(400);assert.equal(document.activeElement.i,last);
press('ArrowUp');press('ArrowUp');press('ArrowDown');advance(200);
assert.equal(document.activeElement.i,last-1);
console.log('PASS immediate OK, hold, release and reversal');
press('ArrowDown');press('ArrowDown');
assert(cursor());
cursor().isConnected=false;
press('Enter');advance(200);
assert.deepEqual(clicked,[13]);
console.log('PASS removed selection does not activate previous channel');
rows.forEach(r=>{r.isConnected=true;r.id='channel'+r.i});
press('ArrowDown');press('ArrowDown');
cursor().id='replacement';
press('Enter');advance(200);
assert.deepEqual(clicked,[13]);
console.log('PASS recycled DOM identity');
const category={matches:s=>s.includes('text-left'),closest:()=>box};
const oldRow={...rows[3],isConnected:false};
const fresh={...rows[4],closest:()=>null,parentElement:box};
box.setAttribute=(key)=>{box.key=key};
const fixture={querySelector:()=>null,querySelectorAll:s=>s.includes('[role=row]')?[oldRow,fresh]:[category]};
const firstItem=Function('document','valid','getComputedStyle',
  part('const guideKind=', 'function rowSelector(')+part('function firstGuideItem(', 'function switchColumn(')+
  'return firstGuideItem;')(fixture,e=>e.isConnected!==false,()=>({overflowY:'auto'}));
assert.equal(firstItem(true),fresh);
assert.equal(box.key,'data-tv-guide');
assert.equal(firstItem(false),category);
console.log('PASS replaced channel list and category lookup');
for(const change of ['remove','recycle']){
  rows.forEach(r=>{r.isConnected=true;r.id='channel'+r.i});
  press('ArrowDown');press('ArrowDown');
  const pending=cursor();
  assert(pending);
  if(change==='remove')pending.isConnected=false;
  else pending.id='another-channel';
  const count=clicked.length;
  advance(200);
  press('Enter');press('Select');
  assert.equal(clicked.length,count,'delayed OK must not open old focus');
  press('ArrowUp');advance(200);
  const expected=document.activeElement.i;
  press('Enter');
  assert.equal(clicked.length,count+1);
  assert.equal(clicked.at(-1),expected);
}
console.log('PASS delayed OK after removal and reuse, then directional recovery');
const filter=Function('channels','dialogSelector',part('function structuralRecords(', 'function install(')+'return structuralRecords;')('[role=row]','dialog');
const textChange={type:'childList',target:{nodeType:1,closest:s=>s!=='dialog'},addedNodes:[{nodeType:3}],removedNodes:[{nodeType:3}]};
const structural={...textChange,removedNodes:[{nodeType:1}]},dialog={...textChange,target:{nodeType:1,closest:()=>true}};
const attr={type:'attributes'};
assert.equal(filter(Array(2500).fill(textChange)).length,0);
assert.deepEqual(filter([attr,textChange,dialog,structural,textChange,attr]),[attr,dialog,structural,attr]);
console.log('PASS 2500 EPG text changes and mixed dialog/row changes');
rows.forEach((r,i)=>{r.nextElementSibling=rows[i+1];r.previousElementSibling=rows[i-1];r.isConnected=true});
box.querySelectorAll=()=>{throw Error('unexpected guide scan')};
box.getBoundingClientRect=()=>({top:0,bottom:500});
for(const r of rows)r.getBoundingClientRect=()=>({top:r.i*65-box.scrollTop,bottom:(r.i+1)*65-box.scrollTop,height:65});
advance(300);
const start=document.activeElement.i;
rows[start+2].hidden=true;
for(let i=0;i<10;i++)press('ArrowDown');
advance(200);
assert.equal(document.activeElement.i,start+11);
assert(Number.isFinite(box.scrollTop));
console.log('PASS sibling navigation skips hidden row');
for(const r of rows){
  r.id='';
  r.firstElementChild={classList:{contains:name=>name==='w-64'},textContent:'Canal '+r.i};
}
const prior=clicked.length;
press('ArrowDown');press('ArrowDown');
cursor().firstElementChild.textContent='Outro canal';
press('Enter');
assert.equal(clicked.length,prior);
press('ArrowUp');press('ArrowUp');
const intended=cursor();
intended.textContent='Canal '+intended.i+' Programa seguinte';
press('Enter');
assert.equal(clicked.length,prior+1);
assert.equal(clicked.at(-1),intended.i);
console.log('PASS rows without IDs distinguish channel changes from updated programs');

const memory=Function('doc','channels','valid','document','labelOf',
  part('function token(', 'function reconcile(')+part('function channelKey(', 'function currentCursor(')+
  'return {token,resolve};')(env.doc,'[role=button].group',e=>!!e&&e.isConnected,
  {querySelectorAll:()=>rows},e=>e.textContent);
const saved=memory.token(intended);
intended.firstElementChild.textContent='Troca de categoria';
assert.equal(memory.resolve(saved),null);
rows[0].firstElementChild.textContent=saved.channelName;
assert.equal(memory.resolve(saved),rows[0]);
console.log('PASS returning to the same channel after a reordered list');
