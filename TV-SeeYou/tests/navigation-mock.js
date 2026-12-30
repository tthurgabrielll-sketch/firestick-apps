/* Lightweight DOM model: logic regression only, not a real device or browser. */
const vm=require('vm'),fs=require('fs'),assert=require('assert'),path=require('path');
let document,window;
const controls='button,a,input,select,textarea,summary';
function match(e,s){
 if(s.includes(',')&&!s.includes(':not('))return s.split(',').some(v=>match(e,v.trim()));
 if(s.includes('[hidden]')||s.includes('[inert]'))return e.a.hidden!=null||e.a.inert!=null||e.a['aria-hidden']==='true'||e.a['data-firetv-back']!=null&&s.includes('data-firetv-back');
 if(s.includes('header')||s.includes('nav'))return ['HEADER','NAV','FOOTER'].includes(e.tagName);
 if(s.includes('[role=dialog]')||s.includes('dialog[open]'))return e.tagName==='DIALOG';
 if(s.includes('[class*='))return false;
 if(s.startsWith('[')&&!s.includes(',')){const k=s.slice(1,-1).split('=')[0];return e.a[k]!=null;}
 if(s.includes('input')&&e.tagName==='INPUT')return true;
 if(s.includes('button')&&e.tagName==='BUTTON')return true;
 if(s.includes('video')&&e.tagName==='VIDEO')return true;
 return s.toUpperCase()===e.tagName;
}
class El {
 constructor(id,tag,b,parent,css={},txt=''){this.id=id;this.tagName=tag.toUpperCase();this.b=b;this.parentElement=parent;this.children=[];this.a={};this.isConnected=true;this.disabled=false;this.textContent=txt;this.css=css;this.scrollTop=0;this.scrollLeft=0;this.scrollHeight=this.clientHeight=b[3];this.scrollWidth=this.clientWidth=b[2];this.style={setProperty(){}};this.classList={add(){},remove(){}};if(parent)parent.children.push(this);}
 getBoundingClientRect(){let [left,top,width,height]=this.b;for(let p=this;p;p=p.parentElement){if(p.a['data-firetv-moved']!=null){top-=p.b[1];break}if(p!==this){left-=p.scrollLeft;top-=p.scrollTop}}if(this.a['data-firetv-back']!=null)width=height=0;return{left,top,width,height,right:left+width,bottom:top+height}}
 getAttribute(k){return this.a[k]??null}
 hasAttribute(k){return k in this.a}
 setAttribute(k,v){this.a[k]=String(v)}
 removeAttribute(k){delete this.a[k]}
 toggleAttribute(k,v){v?this.setAttribute(k,''):this.removeAttribute(k)}
 matches(s){return match(this,s)}
 closest(s){for(let p=this;p;p=p.parentElement)if(match(p,s))return p;return null}
 contains(e){for(let p=e;p;p=p.parentElement)if(p===this)return true;return false}
 focus(){document.activeElement=this;document.listeners.focusin?.({target:this})}
 scrollIntoView(){if(this.parentElement?.id==='catalog'){const p=this.parentElement,b=this.getBoundingClientRect(),r=p.getBoundingClientRect();if(b.bottom>r.bottom)p.scrollTop+=b.bottom-r.bottom;if(b.top<r.top)p.scrollTop=Math.max(0,p.scrollTop+b.top-r.top)}}
 appendChild(e){this.children.push(e)}
 querySelectorAll(s){return walk(this).slice(1).filter(e=>match(e,s))}
 querySelector(s){return this.querySelectorAll(s)[0]||null}
 dispatchEvent(){}
 click(){this.clicks=(this.clicks||0)+1}
}
class In extends El{get value(){return this.v||''}set value(v){this.v=v}}
function walk(e){return[e,...e.children.flatMap(walk)]}
let html=new El('html','html',[0,0,1000,600],null),body=new El('body','body',[0,0,1000,600],html);
let content=new El('catalog','div',[0,80,1000,490],body,{overflowY:'auto'});content.scrollHeight=900;
let input=new In('search','input',[20,90,200,50],content);input.setAttribute('placeholder','Buscar canal');input.setAttribute('type','search');
let c0=new El('c0','button',[20,160,200,55],content),c1=new El('c1','button',[20,240,200,55],content),c2=new El('c2','button',[20,320,200,55],content);
let nav=new El('bottomNav',process.env.FIRETV_PLAIN_MENU?'div':'nav',[0,530,1000,70],body,{position:'fixed'});
let b0=new El('b0','button',[0,530,330,70],nav,{},'Início'),b1=new El('b1','button',[330,530,330,70],nav,{},'Ao vivo'),b2=new El('b2','button',[660,530,330,70],nav,{},'Buscar');
let back=new El('back','button',[810,520,120,50],content,{},'Voltar');
document={body,documentElement:html,scrollingElement:html,activeElement:body,listeners:{},
 querySelector:s=>html.querySelector(s),querySelectorAll:s=>html.querySelectorAll(s),
 getElementById:id=>walk(html).find(e=>e.id===id),createElement:t=>new El('style',t,[0,0,0,0],null),
 addEventListener(k,f){this.listeners[k]=f},elementFromPoint(x,y){return walk(html).filter(e=>e.matches(controls)).find(e=>{let r=e.getBoundingClientRect();return x>=r.left&&x<=r.right&&y>=r.top&&y<=r.bottom})}};
window={innerWidth:1000,innerHeight:600,addEventListener(){}};window.top=window;
let history={state:{key:'test'},pushState(){},replaceState(){}},location={pathname:'/explore',search:'',hash:''};
let pending=[];const requestAnimationFrame=f=>{pending.push(f)};
vm.runInNewContext(fs.readFileSync(path.join(__dirname,'../tv/assets/navigation.js'),'utf8'),{
 document,window,history,location,innerWidth:1000,innerHeight:600,sessionStorage:{getItem:()=>null,setItem(){}},
 requestAnimationFrame,setTimeout:()=>1,clearTimeout(){},
 getComputedStyle:e=>({display:e.a['data-firetv-back']!=null?'none':'block',visibility:'visible',opacity:'1',overflowY:'visible',overflowX:'visible',position:'static',paddingTop:'0px',...e.css}),
 MutationObserver:class{observe(){}},HTMLInputElement:In,HTMLTextAreaElement:In,Event:class{},KeyboardEvent:class{}});
while(pending.length)pending.shift()();
const r=window.__tvRemote, active=()=>document.activeElement.id;
assert(nav.hasAttribute('data-firetv-moved'),'original nav repositioned');
assert.equal(nav.getBoundingClientRect().top,0);
assert(back.hasAttribute('data-firetv-back'),'exact Back button hidden');
input.focus();assert.equal(r.target().editable,true);
r.move('down');assert.equal(active(),'c0');
r.move('down');assert.equal(active(),'c1');
r.move('down');assert.equal(active(),'c2');
r.move('down');assert.equal(active(),'c2','catalog end does not enter menu');
assert(r.focusMenu());assert.equal(active(),'b0');
r.move('right');assert.equal(active(),'b1');
r.move('right');assert.equal(active(),'b2');
r.move('right');assert.equal(active(),'b2');
r.move('down');assert.equal(active(),'c2','menu returns last catalog choice');
b0.focus();assert.equal(active(),'c2','site autofocus to nav does not interrupt catalog');
content.scrollTop=0;assert.equal(r.search('Canal teste'),true);assert.equal(input.value,'Canal teste');
assert.equal(r.back(),true);assert.equal(back.clicks,1);
console.log('PASS: 17 synthetic DOM assertions (not Android TV testing)');
